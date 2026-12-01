package pl.anarchiaffa.kalendarz.boss;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Stray;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Boss "Zimowy Grzmot": niewidzialny Husk (hitbox + AI) + ItemDisplay z modelem 3D (CMD z texture packa).
 * Fazy wg HP, odliczanie, nagrody, zabezpieczenia areny.
 */
public final class BossManager implements Listener {
    private static final String TAG = "kal_boss";
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final KalendarzPlugin plugin;
    private final BossConfig cfg;
    private final Random rnd = new Random();

    private Husk boss;
    private ItemDisplay display;
    private BossBar bar;
    private BukkitTask tick;
    private BukkitTask schedule;
    private BukkitTask countdownTask;
    private BossBar countdownBar;

    private final Map<UUID, Double> damage = new HashMap<>();
    private final Set<UUID> minions = new HashSet<>();
    private UUID lastHit;
    private long startMs;
    private int phase;
    private int ticks;
    private int sec;
    private String lastTrigger = "";

    public BossManager(KalendarzPlugin plugin) {
        this.plugin = plugin;
        this.cfg = new BossConfig(plugin);
        cleanupOrphans();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        schedule = Bukkit.getScheduler().runTaskTimer(plugin, this::scheduleCheck, 20L, 20L);
    }

    public BossConfig config() { return cfg; }
    public void reloadConfig() { cfg.reload(); }
    public boolean isActive() { return boss != null && boss.isValid(); }
    public boolean isCounting() { return countdownTask != null; }

    public String status() {
        if (isActive()) {
            double max = attrValue(boss, Attribute.MAX_HEALTH);
            return "AKTYWNY - HP " + Math.round(boss.getHealth()) + "/" + Math.round(max)
                    + ", faza " + phase + ", graczy z obrażeniami: " + damage.size();
        }
        if (isCounting()) return "odliczanie do spawnu";
        return "nieaktywny";
    }

    private void cleanupOrphans() {
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG)) e.remove();
        }
    }

    // ---------- harmonogram i odliczanie ----------

    private void scheduleCheck() {
        if (isActive() || isCounting()) return;
        ZoneId zone;
        try {
            zone = ZoneId.of(plugin.getConfig().getString("timezone", "Europe/Warsaw"));
        } catch (Exception e) {
            zone = ZoneId.systemDefault();
        }
        String now = LocalTime.now(zone).format(HHMM);
        if (cfg.list("spawn-times").contains(now) && !now.equals(lastTrigger)) {
            lastTrigger = now;
            startCountdown();
        }
    }

    public boolean startCountdown() {
        if (isActive() || isCounting()) return false;
        if (cfg.arena() == null) {
            plugin.getLogger().warning("Boss: arena nie jest ustawiona (/bossadmin arena ustaw).");
            return false;
        }
        final int total = Math.max(1, cfg.i("countdown-seconds"));
        Bukkit.broadcast(Util.raw(plugin.prefix() + "&b" + strip(cfg.s("name"))
                + " &7pojawi się za &f" + total + "s&7! Wejdź na arenę: &f/event"));
        countdownBar = Bukkit.createBossBar("§bBoss za " + total + "s", BarColor.BLUE, BarStyle.SOLID);
        for (Player p : Bukkit.getOnlinePlayers()) countdownBar.addPlayer(p);

        final int[] left = {total};
        countdownTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            left[0]--;
            if (left[0] <= 0) {
                stopCountdown();
                spawnAtArena();
                return;
            }
            countdownBar.setTitle("§bZimowy Grzmot pojawi się za §f" + left[0] + "s");
            countdownBar.setProgress(Math.max(0.0, Math.min(1.0, left[0] / (double) total)));
        }, 20L, 20L);
        return true;
    }

    private void stopCountdown() {
        if (countdownTask != null) { countdownTask.cancel(); countdownTask = null; }
        if (countdownBar != null) { countdownBar.removeAll(); countdownBar = null; }
    }

    // ---------- spawn ----------

    public boolean spawnAtArena() {
        Location a = cfg.arena();
        if (a == null) return false;
        return spawn(a);
    }

    public boolean spawn(Location loc) {
        if (isActive() || loc.getWorld() == null) return false;
        stopCountdown();
        World w = loc.getWorld();

        boss = w.spawn(loc, Husk.class, h -> {
            h.addScoreboardTag(TAG);
            h.setInvisible(true);
            h.setSilent(true);
            h.setBaby(false);
            h.setShouldBurnInDay(false);
            h.setPersistent(false);
            h.setRemoveWhenFarAway(false);
            h.setCanPickupItems(false);
            h.customName(Util.raw(cfg.s("name")));
            h.setCustomNameVisible(true);
            setAttr(h, Attribute.MAX_HEALTH, cfg.d("hp"));
            setAttr(h, Attribute.ATTACK_DAMAGE, cfg.d("damage"));
            setAttr(h, Attribute.MOVEMENT_SPEED, cfg.d("speed"));
            setAttr(h, Attribute.KNOCKBACK_RESISTANCE, cfg.d("knockback-resistance"));
            setAttr(h, Attribute.SCALE, cfg.d("scale"));
            h.setHealth(cfg.d("hp"));
        });

        display = w.spawn(loc, ItemDisplay.class, d -> {
            d.addScoreboardTag(TAG);
            d.setPersistent(false);
            d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTeleportDuration(2);
            d.setViewRange(2.0f);
        });
        applyDisplay();

        damage.clear();
        minions.clear();
        lastHit = null;
        startMs = System.currentTimeMillis();
        phase = 1;
        ticks = 0;
        sec = 0;

        bar = Bukkit.createBossBar("§bZimowy Grzmot", BarColor.BLUE, BarStyle.SEGMENTED_10);
        bar.setProgress(1.0);

        Bukkit.broadcast(Util.raw(plugin.prefix() + "&b" + strip(cfg.s("name")) + " &7pojawił się na arenie! &f/event"));
        w.playSound(loc, Sound.ENTITY_ENDER_DRAGON_GROWL, 4f, 0.8f);

        tick = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        return true;
    }

    private ItemStack modelItem() {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        setCmd(m, cfg.i("model-cmd"));
        it.setItemMeta(m);
        return it;
    }

    @SuppressWarnings("deprecation")
    private void setCmd(ItemMeta m, int cmd) { m.setCustomModelData(cmd); }

    /** Odswieza model/skale/wysokosc/obrot (edycja na zywo z panelu). */
    public void applyDisplay() {
        if (display == null || !display.isValid()) return;
        float s = (float) cfg.d("scale");
        float y = (float) (0.5 * s + cfg.d("y-offset"));
        display.setItemStack(modelItem());
        display.setTransformation(new Transformation(new Vector3f(0f, y, 0f), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f()));
        if (boss != null && boss.isValid()) {
            setAttr(boss, Attribute.SCALE, cfg.d("scale"));
            boss.customName(Util.raw(cfg.s("name")));
        }
    }

    // ---------- petla ----------

    private void tick() {
        if (!isActive()) { finish(false); return; }
        ticks++;
        if (display != null && display.isValid()) {
            Location l = boss.getLocation();
            l.setYaw(l.getYaw() + (float) cfg.d("yaw-offset"));
            l.setPitch(0f);
            display.teleport(l);
        }
        if (ticks % 20 == 0) secondTick();
    }

    private void secondTick() {
        sec++;
        long limit = cfg.i("time-limit-min") * 60L;
        long elapsed = (System.currentTimeMillis() - startMs) / 1000L;
        if (limit > 0 && elapsed >= limit) {
            Bukkit.broadcast(Util.raw(plugin.prefix() + "&c" + strip(cfg.s("name")) + " &7uciekł... Nikt go nie pokonał."));
            finish(false);
            return;
        }

        double max = Math.max(1.0, attrValue(boss, Attribute.MAX_HEALTH));
        double frac = Math.max(0.0, Math.min(1.0, boss.getHealth() / max));
        int np = frac <= cfg.d("phase3") ? 3 : (frac <= cfg.d("phase2") ? 2 : 1);
        if (np != phase) {
            phase = np;
            announcePhase();
        }

        applyDisplay();
        Location center = center();
        String left = limit > 0 ? Util.duration((limit - elapsed) * 1000L) : "-";
        bar.setTitle("§b§l" + strip(cfg.s("name")) + " §7| faza §f" + phase + " §7| czas §f" + left);
        bar.setProgress(frac);
        for (Player p : boss.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(center) <= Math.pow(cfg.radius() + 30, 2)) bar.addPlayer(p);
            else bar.removePlayer(p);
        }

        // pilnuj bossa w obrebie areny
        if (boss.getLocation().distanceSquared(center) > Math.pow(cfg.radius() + 10, 2)) boss.teleport(center);
        if (boss.getTarget() == null) {
            Player near = nearestPlayer();
            if (near != null) boss.setTarget(near);
        }

        if (sec % Math.max(1, cfg.i("minion-interval")) == 0) spawnMinions();
        if (phase >= 2 && sec % Math.max(1, cfg.i("freeze-interval")) == 0) freezeRandom();
        if (phase >= 2 && sec % Math.max(1, cfg.i("icicle-interval")) == 0) icicles();
        if (phase >= 3 && sec % Math.max(1, cfg.i("slam-interval")) == 0) slam();
        if (phase >= 3) blizzard();
    }

    private void announcePhase() {
        String text = phase == 2 ? "&bZimowy Grzmot zamraża graczy i zrzuca sople!"
                : "&cZimowy Grzmot wpada w szał! Uderzenia i zamieć!";
        Bukkit.broadcast(Util.raw(plugin.prefix() + text));
        boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_WITHER_SPAWN, 2f, 1.4f);
    }

    // ---------- umiejetnosci ----------

    private void spawnMinions() {
        minions.removeIf(id -> {
            Entity e = Bukkit.getEntity(id);
            return e == null || !e.isValid();
        });
        if (minions.size() > 12) return;
        int count = Math.max(0, cfg.i("minion-count"));
        for (int i = 0; i < count; i++) {
            Location l = boss.getLocation().add(rnd.nextInt(7) - 3, 0, rnd.nextInt(7) - 3);
            Stray m = boss.getWorld().spawn(l, Stray.class, s -> {
                s.addScoreboardTag(TAG);
                s.setPersistent(false);
                s.setRemoveWhenFarAway(true);
                s.customName(Util.raw("&3Lodowy sługa"));
                setAttr(s, Attribute.MAX_HEALTH, 20.0);
                s.setHealth(20.0);
            });
            minions.add(m.getUniqueId());
        }
    }

    private void freezeRandom() {
        List<Player> list = arenaPlayers();
        if (list.isEmpty()) return;
        Player p = list.get(rnd.nextInt(list.size()));
        int t = Math.max(1, cfg.i("freeze-seconds")) * 20;
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, t, 6, false, false));
        p.setFreezeTicks(Math.min(p.getMaxFreezeTicks() + 40, t));
        p.showTitle(Title.title(Util.raw("&b&lZAMROŻONY"), Util.raw("&7Zimowy Grzmot cię unieruchomił")));
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.02);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.5f, 0.6f);
    }

    private void icicles() {
        List<Player> list = arenaPlayers();
        if (list.isEmpty()) return;
        Player target = list.get(rnd.nextInt(list.size()));
        final Location spot = target.getLocation().add(rnd.nextInt(7) - 3, 0, rnd.nextInt(7) - 3);
        final double dmg = Math.max(2.0, cfg.d("slam-damage") * 0.75);
        new BukkitRunnable() {
            int n = 0;
            @Override
            public void run() {
                if (!isActive()) { cancel(); return; }
                n++;
                spot.getWorld().spawnParticle(Particle.SNOWFLAKE, spot.clone().add(0, 0.3, 0), 25, 1.2, 0.1, 1.2, 0.0);
                if (n >= 5) {
                    spot.getWorld().playSound(spot, Sound.BLOCK_GLASS_BREAK, 2f, 0.8f);
                    spot.getWorld().spawnParticle(Particle.CLOUD, spot.clone().add(0, 1, 0), 40, 1, 1, 1, 0.05);
                    for (Player p : spot.getWorld().getPlayers()) {
                        if (p.getLocation().distanceSquared(spot) <= 6.25) p.damage(dmg, boss);
                    }
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 8L);
    }

    private void slam() {
        Location c = boss.getLocation();
        double r = cfg.d("slam-radius");
        double dmg = cfg.d("slam-damage");
        c.getWorld().spawnParticle(Particle.EXPLOSION, c, 6, r / 3, 0.3, r / 3, 0.0);
        c.getWorld().spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 0.5, 0), 120, r / 2, 0.4, r / 2, 0.05);
        c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.6f);
        for (Player p : c.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(c) > r * r) continue;
            p.damage(dmg, boss);
            Vector dir = p.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (dir.lengthSquared() > 0.0001) dir.normalize().multiply(1.2);
            dir.setY(0.6);
            p.setVelocity(dir);
        }
    }

    private void blizzard() {
        Location c = center();
        double r = cfg.d("blizzard-radius");
        double dmg = cfg.d("blizzard-damage");
        for (Player p : boss.getWorld().getPlayers()) {
            double d2 = p.getLocation().distanceSquared(boss.getLocation());
            if (d2 > r * r && d2 < Math.pow(cfg.radius() + 40, 2)) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1, false, false));
                p.setFreezeTicks(Math.min(p.getMaxFreezeTicks() + 20, p.getFreezeTicks() + 60));
                if (dmg > 0) p.damage(dmg);
            }
        }
        c.getWorld().spawnParticle(Particle.SNOWFLAKE, boss.getLocation().add(0, 2, 0), 40, r / 2, 3, r / 2, 0.02);
    }

    // ---------- pomocnicze ----------

    private Location center() {
        Location a = cfg.arena();
        return a != null && a.getWorld() != null && boss != null && a.getWorld().equals(boss.getWorld()) ? a : boss.getLocation();
    }

    private List<Player> arenaPlayers() {
        List<Player> out = new ArrayList<>();
        if (!isActive()) return out;
        Location c = center();
        double r2 = Math.pow(cfg.radius() + 5, 2);
        for (Player p : boss.getWorld().getPlayers()) {
            if (p.isDead() || p.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            if (p.getLocation().distanceSquared(c) <= r2) out.add(p);
        }
        return out;
    }

    private Player nearestPlayer() {
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (Player p : arenaPlayers()) {
            if (p.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            double d = p.getLocation().distanceSquared(boss.getLocation());
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    private static void setAttr(LivingEntity e, Attribute a, double v) {
        AttributeInstance inst = e.getAttribute(a);
        if (inst != null) inst.setBaseValue(v);
    }

    private static double attrValue(LivingEntity e, Attribute a) {
        AttributeInstance inst = e.getAttribute(a);
        return inst == null ? 1.0 : inst.getValue();
    }

    private static String strip(String s) { return s == null ? "" : s.replaceAll("&[0-9a-fk-orA-FK-OR]", ""); }

    // ---------- zakonczenie ----------

    /** Zabija bossa bez nagrod (komenda admina). */
    public void killBoss() {
        if (isActive()) {
            Bukkit.broadcast(Util.raw(plugin.prefix() + "&cBoss został usunięty przez administratora."));
        }
        stopCountdown();
        finish(false);
    }

    public void shutdown() {
        if (schedule != null) schedule.cancel();
        stopCountdown();
        finish(false);
    }

    private void finish(boolean killed) {
        if (tick != null) { tick.cancel(); tick = null; }
        List<Map.Entry<UUID, Double>> ranking = new ArrayList<>(damage.entrySet());
        ranking.sort(Comparator.comparingDouble((Map.Entry<UUID, Double> e) -> e.getValue()).reversed());
        UUID last = lastHit;
        if (killed) distributeRewards(ranking, last);

        if (boss != null) boss.remove();
        if (display != null) display.remove();
        for (UUID id : minions) {
            Entity e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        minions.clear();
        if (bar != null) { bar.removeAll(); bar = null; }
        boss = null;
        display = null;
        damage.clear();
        lastHit = null;
        phase = 0;
    }

    private void distributeRewards(List<Map.Entry<UUID, Double>> rank, UUID last) {
        Bukkit.broadcast(Util.raw(plugin.prefix() + "&b" + strip(cfg.s("name")) + " &7został pokonany!"));
        String[] keys = {"top1", "top2", "top3"};
        Set<UUID> given = new HashSet<>();
        for (int i = 0; i < Math.min(3, rank.size()); i++) {
            UUID id = rank.get(i).getKey();
            String name = Bukkit.getOfflinePlayer(id).getName();
            Bukkit.broadcast(Util.raw("&6#" + (i + 1) + " &f" + (name == null ? "?" : name)
                    + " &7- &c" + Math.round(rank.get(i).getValue()) + " obrażeń"));
            Player p = Bukkit.getPlayer(id);
            if (p != null) giveReward(p, keys[i]);
            given.add(id);
        }
        double min = cfg.d("min-damage");
        for (Map.Entry<UUID, Double> e : rank) {
            if (given.contains(e.getKey()) || e.getValue() < min) continue;
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) giveReward(p, "udzial");
        }
        if (last != null) {
            Player p = Bukkit.getPlayer(last);
            if (p != null) {
                Bukkit.broadcast(Util.raw("&6Ostatni cios: &f" + p.getName()));
                giveReward(p, "ostatni");
            }
        }
    }

    private void giveReward(Player p, String key) {
        plugin.service().give(p, cfg.rewardItems(key), cfg.rewardCommands(key));
    }

    // ---------- zdarzenia ----------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!isActive() || !e.getEntity().equals(boss)) return;
        Player p = null;
        if (e.getDamager() instanceof Player pl) p = pl;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl2) p = pl2;
        if (p == null) return;
        double dealt = Math.min(e.getFinalDamage(), boss.getHealth());
        damage.merge(p.getUniqueId(), dealt, Double::sum);
        lastHit = p.getUniqueId();
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (isActive() || boss != null) {
            if (e.getEntity().equals(boss)) {
                e.getDrops().clear();
                e.setDroppedExp(0);
                finish(true);
                return;
            }
        }
        if (minions.remove(e.getEntity().getUniqueId())) {
            e.getDrops().clear();
            e.setDroppedExp(0);
        }
    }

    private boolean inArena(Location l) {
        if (!isActive() || l == null || l.getWorld() == null) return false;
        Location c = cfg.arena();
        if (c == null || c.getWorld() == null || !c.getWorld().equals(l.getWorld())) return false;
        return l.distanceSquared(c) <= Math.pow(cfg.radius() + 15, 2);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (!cfg.b("protect-pearls")) return;
        if (e.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return;
        if (inArena(e.getFrom()) || inArena(e.getTo())) {
            e.setCancelled(true);
            Util.msg(e.getPlayer(), "&cEnder perły są zablokowane podczas walki z bossem.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent e) {
        if (!cfg.b("protect-elytra") || !e.isGliding()) return;
        if (e.getEntity() instanceof Player p && inArena(p.getLocation())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (cfg.b("protect-blocks") && inArena(e.getBlock().getLocation()) && !e.getPlayer().hasPermission("kalendarz.admin")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (cfg.b("protect-blocks") && inArena(e.getBlock().getLocation()) && !e.getPlayer().hasPermission("kalendarz.admin")) {
            e.setCancelled(true);
        }
    }
}
