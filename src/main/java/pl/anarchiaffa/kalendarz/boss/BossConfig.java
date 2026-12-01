package pl.anarchiaffa.kalendarz.boss;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** boss.yml - wszystkie ustawienia bossa (edytowane z panelu /bossadmin). */
public final class BossConfig {
    private final KalendarzPlugin plugin;
    private final File file;
    private YamlConfiguration cfg;

    public BossConfig(KalendarzPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "boss.yml");
        if (!file.exists()) plugin.saveResource("boss.yml", false);
        reload();
    }

    public void reload() {
        cfg = YamlConfiguration.loadConfiguration(file);
        var in = plugin.getResource("boss.yml");
        if (in != null) {
            cfg.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
        }
    }

    public void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Nie udalo sie zapisac boss.yml: " + e.getMessage());
        }
    }

    public double d(String k) { return cfg.getDouble(k); }
    public int i(String k) { return cfg.getInt(k); }
    public String s(String k) { return cfg.getString(k, ""); }
    public boolean b(String k) { return cfg.getBoolean(k); }
    public boolean has(String k) { return cfg.contains(k); }
    public List<String> list(String k) { return new ArrayList<>(cfg.getStringList(k)); }

    public void set(String k, Object v) {
        cfg.set(k, v);
        save();
    }

    // ---------- arena ----------

    public Location arena() {
        World w = Bukkit.getWorld(cfg.getString("arena.world", ""));
        if (w == null) return null;
        return new Location(w, cfg.getDouble("arena.x"), cfg.getDouble("arena.y"), cfg.getDouble("arena.z"),
                (float) cfg.getDouble("arena.yaw"), (float) cfg.getDouble("arena.pitch"));
    }

    public void setArena(Location l) {
        cfg.set("arena.world", l.getWorld().getName());
        cfg.set("arena.x", l.getX());
        cfg.set("arena.y", l.getY());
        cfg.set("arena.z", l.getZ());
        cfg.set("arena.yaw", (double) l.getYaw());
        cfg.set("arena.pitch", (double) l.getPitch());
        save();
    }

    public double radius() { return cfg.getDouble("arena.radius", 40.0); }

    // ---------- nagrody ----------

    public List<ItemStack> rewardItems(String key) {
        List<ItemStack> out = new ArrayList<>();
        List<?> raw = cfg.getList("rewards." + key + ".items");
        if (raw != null) for (Object o : raw) if (o instanceof ItemStack it) out.add(it);
        return out;
    }

    public void setRewardItems(String key, List<ItemStack> items) {
        cfg.set("rewards." + key + ".items", items);
        save();
    }

    public List<String> rewardCommands(String key) { return list("rewards." + key + ".commands"); }

    public void setRewardCommands(String key, List<String> cmds) {
        cfg.set("rewards." + key + ".commands", cmds);
        save();
    }

    public static final List<String> REWARD_KEYS = List.of("top1", "top2", "top3", "udzial", "ostatni");
}
