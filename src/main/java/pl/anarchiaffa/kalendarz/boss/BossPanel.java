package pl.anarchiaffa.kalendarz.boss;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

import java.util.ArrayList;
import java.util.List;

/** Pelny panel administracyjny bossa (/bossadmin panel). */
public final class BossPanel implements Listener {
    public static final class Holder implements InventoryHolder {
        public Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    record Stat(String key, String name, Material mat, double step, double min, double max, boolean integer) {}

    private static final List<Stat> STATS = List.of(
            new Stat("hp", "&cŻycie (HP)", Material.GOLDEN_APPLE, 50, 10, 100000, false),
            new Stat("damage", "&6Obrażenia bossa", Material.IRON_SWORD, 1, 0, 500, false),
            new Stat("speed", "&bPrędkość", Material.SUGAR, 0.02, 0.05, 1.0, false),
            new Stat("scale", "&aSkala (rozmiar)", Material.SLIME_BALL, 0.1, 0.3, 6, false),
            new Stat("y-offset", "&eWysokość modelu", Material.LADDER, 0.1, -5, 5, false),
            new Stat("yaw-offset", "&dObrót modelu (stopnie)", Material.COMPASS, 15, 0, 360, false),
            new Stat("time-limit-min", "&7Limit czasu (min, 0 = brak)", Material.CLOCK, 1, 0, 120, true),
            new Stat("minion-interval", "&2Sługi co (s)", Material.ZOMBIE_HEAD, 5, 5, 300, true),
            new Stat("minion-count", "&2Liczba sług", Material.ROTTEN_FLESH, 1, 0, 20, true),
            new Stat("freeze-interval", "&bZamrożenie co (s)", Material.PACKED_ICE, 5, 5, 300, true),
            new Stat("freeze-seconds", "&bCzas zamrożenia (s)", Material.BLUE_ICE, 1, 1, 60, true),
            new Stat("slam-interval", "&cUderzenie co (s)", Material.ANVIL, 5, 5, 300, true),
            new Stat("slam-radius", "&cPromień uderzenia", Material.TNT, 1, 2, 30, false),
            new Stat("blizzard-radius", "&fPromień zamieci", Material.SNOW_BLOCK, 2, 5, 100, false),
            new Stat("phase2", "&6Próg fazy 2 (ułamek HP)", Material.ORANGE_DYE, 0.05, 0.1, 0.95, false),
            new Stat("phase3", "&4Próg fazy 3 (ułamek HP)", Material.RED_DYE, 0.05, 0.05, 0.9, false),
            new Stat("min-damage", "&aMin. obrażeń do nagrody", Material.EMERALD, 10, 0, 10000, false));

    private static final int SPAWN = 45, KILL = 46, ARENA_SET = 47, ARENA_TP = 48, STATUS = 49, COUNTDOWN = 50, RELOAD = 53;
    private static final int R_TOP1 = 37, R_TOP2 = 38, R_TOP3 = 39, R_PART = 40, R_LAST = 41;

    private final KalendarzPlugin plugin;

    public BossPanel(KalendarzPlugin plugin) { this.plugin = plugin; }

    private static int slotFor(int index) { return 10 + (index / 7) * 9 + (index % 7); }

    public void open(Player p) {
        Holder h = new Holder();
        Inventory inv = Bukkit.createInventory(h, 54, Util.raw("&8Panel bossa: Zimowy Grzmot"));
        h.inv = inv;
        render(inv);
        p.openInventory(inv);
    }

    private void render(Inventory inv) {
        BossConfig c = plugin.boss().config();
        ItemStack filler = Util.named(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < 54; i++) inv.setItem(i, filler);

        for (int i = 0; i < STATS.size(); i++) {
            Stat s = STATS.get(i);
            double v = c.d(s.key());
            String val = s.integer() ? String.valueOf((int) v) : String.valueOf(Math.round(v * 100.0) / 100.0);
            List<String> lore = new ArrayList<>();
            lore.add("&7Aktualnie: &f" + val);
            lore.add("");
            lore.add("&eLewy: &f+" + fmt(s.step(), s.integer()) + " &8| &ePrawy: &f-" + fmt(s.step(), s.integer()));
            lore.add("&eShift: &fx10");
            inv.setItem(slotFor(i), Util.named(s.mat(), s.name(), lore));
        }

        inv.setItem(R_TOP1, Util.named(Material.GOLD_BLOCK, "&6Nagroda: Miejsce 1", rewardLore(c, "top1")));
        inv.setItem(R_TOP2, Util.named(Material.IRON_BLOCK, "&7Nagroda: Miejsce 2", rewardLore(c, "top2")));
        inv.setItem(R_TOP3, Util.named(Material.COPPER_BLOCK, "&cNagroda: Miejsce 3", rewardLore(c, "top3")));
        inv.setItem(R_PART, Util.named(Material.CHEST, "&aNagroda: Udział", rewardLore(c, "udzial")));
        inv.setItem(R_LAST, Util.named(Material.NETHER_STAR, "&dNagroda: Ostatni cios", rewardLore(c, "ostatni")));

        inv.setItem(SPAWN, Util.named(Material.EMERALD_BLOCK, "&aSpawn bossa (arena)", List.of("&7Natychmiast, bez odliczania")));
        inv.setItem(KILL, Util.named(Material.REDSTONE_BLOCK, "&cUsuń bossa", List.of("&7Bez nagród")));
        inv.setItem(ARENA_SET, Util.named(Material.COMPASS, "&eUstaw arenę tutaj",
                List.of("&7Środek areny = Twoja pozycja", "&7Promień: &f" + c.radius())));
        inv.setItem(ARENA_TP, Util.named(Material.ENDER_PEARL, "&bTeleport na arenę", null));
        inv.setItem(STATUS, Util.named(Material.BOOK, "&6Status", List.of("&f" + plugin.boss().status(),
                "&7Godziny: &f" + String.join(", ", c.list("spawn-times")), "&7Zmiana: &f/bossadmin czas dodaj|usun")));
        inv.setItem(COUNTDOWN, Util.named(Material.CLOCK, "&aStart z odliczaniem", List.of("&7Ogłoszenie + bossbar")));
        inv.setItem(RELOAD, Util.named(Material.LIME_DYE, "&aPrzeładuj boss.yml", null));
    }

    private List<String> rewardLore(BossConfig c, String key) {
        List<String> lore = new ArrayList<>();
        lore.add("&7Itemy: &f" + c.rewardItems(key).size());
        lore.add("&7Komendy: &f" + c.rewardCommands(key).size());
        lore.add("");
        lore.add("&eKliknij, aby edytować itemy");
        lore.add("&7Komendy: &f/bossadmin nagroda komenda ...");
        return lore;
    }

    private static String fmt(double v, boolean integer) { return integer ? String.valueOf((int) v) : String.valueOf(v); }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != top) return;
        if (!p.hasPermission("kalendarz.admin")) return;

        BossManager boss = plugin.boss();
        BossConfig c = boss.config();
        int slot = e.getRawSlot();

        // statystyki
        for (int i = 0; i < STATS.size(); i++) {
            if (slotFor(i) != slot) continue;
            Stat s = STATS.get(i);
            double mul = e.isShiftClick() ? 10 : 1;
            double delta = s.step() * mul * (e.isRightClick() ? -1 : 1);
            double nv = Math.max(s.min(), Math.min(s.max(), c.d(s.key()) + delta));
            nv = Math.round(nv * 100.0) / 100.0;
            if (s.integer()) c.set(s.key(), (int) Math.round(nv)); else c.set(s.key(), nv);
            boss.applyDisplay();
            render(top);
            return;
        }

        switch (slot) {
            case R_TOP1 -> plugin.bossRewardGui().open(p, "top1");
            case R_TOP2 -> plugin.bossRewardGui().open(p, "top2");
            case R_TOP3 -> plugin.bossRewardGui().open(p, "top3");
            case R_PART -> plugin.bossRewardGui().open(p, "udzial");
            case R_LAST -> plugin.bossRewardGui().open(p, "ostatni");
            case SPAWN -> {
                if (!boss.spawnAtArena()) Util.msg(p, "&cNie można zespawnować (boss już jest lub brak areny).");
                render(top);
            }
            case KILL -> { boss.killBoss(); render(top); }
            case ARENA_SET -> {
                c.setArena(p.getLocation());
                Util.msg(p, "&aUstawiono arenę w Twojej pozycji.");
                render(top);
            }
            case ARENA_TP -> {
                if (c.arena() == null) Util.msg(p, "&cArena nie jest ustawiona.");
                else p.teleport(c.arena());
            }
            case COUNTDOWN -> {
                if (!boss.startCountdown()) Util.msg(p, "&cNie można rozpocząć (boss aktywny, trwa odliczanie lub brak areny).");
                render(top);
            }
            case RELOAD -> {
                boss.reloadConfig();
                boss.applyDisplay();
                render(top);
                Util.msg(p, "&aPrzeładowano boss.yml.");
            }
            default -> { }
        }
    }
}
