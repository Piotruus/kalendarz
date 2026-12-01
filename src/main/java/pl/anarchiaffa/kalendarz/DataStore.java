package pl.anarchiaffa.kalendarz;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Dane graczy: postep w kalendarzach, flaga Premium z bona, skrzynka odbioru. */
public final class DataStore {
    private final KalendarzPlugin plugin;
    private final File file;
    private YamlConfiguration cfg;

    public DataStore(KalendarzPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
        reload();
    }

    public void reload() {
        cfg = YamlConfiguration.loadConfiguration(file);
    }

    public void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Nie udalo sie zapisac data.yml: " + e.getMessage());
        }
    }

    private String p(UUID id) { return "players." + id; }

    public int getDay(UUID id, CalType t) { return cfg.getInt(p(id) + "." + t.key() + ".day", 0); }
    public long getLast(UUID id, CalType t) { return cfg.getLong(p(id) + "." + t.key() + ".last", 0L); }
    public void setDay(UUID id, CalType t, int day) { cfg.set(p(id) + "." + t.key() + ".day", day); }
    public void setLast(UUID id, CalType t, long ms) { cfg.set(p(id) + "." + t.key() + ".last", ms); }

    public boolean hasVoucherPremium(UUID id) { return cfg.getBoolean(p(id) + ".premium", false); }
    public void setVoucherPremium(UUID id, boolean v) { cfg.set(p(id) + ".premium", v ? true : null); }

    public void resetPlayer(UUID id, CalType t) {
        if (t == null) {
            cfg.set(p(id) + "." + CalType.NORMAL.key(), null);
            cfg.set(p(id) + "." + CalType.PREMIUM.key(), null);
        } else {
            cfg.set(p(id) + "." + t.key(), null);
        }
    }

    public List<ItemStack> getMailbox(UUID id) {
        List<ItemStack> out = new ArrayList<>();
        List<?> raw = cfg.getList(p(id) + ".mailbox");
        if (raw != null) for (Object o : raw) if (o instanceof ItemStack it) out.add(it);
        return out;
    }

    public void setMailbox(UUID id, List<ItemStack> items) {
        cfg.set(p(id) + ".mailbox", items.isEmpty() ? null : items);
    }

    public void addMailbox(UUID id, Collection<ItemStack> items) {
        List<ItemStack> cur = getMailbox(id);
        cur.addAll(items);
        setMailbox(id, cur);
    }

    public java.util.Set<String> playerKeys() {
        ConfigurationSection s = cfg.getConfigurationSection("players");
        return s == null ? new java.util.HashSet<>() : s.getKeys(false);
    }

    /** Cofa postep tak, by dzien `day` i kolejne byly znowu do odebrania (+ reset cooldownu). */
    public void resetFromDay(UUID id, CalType t, int day) {
        if (getDay(id, t) >= day) {
            setDay(id, t, day - 1);
            setLast(id, t, 0L);
        }
    }

    public int premiumCount() {
        ConfigurationSection s = cfg.getConfigurationSection("players");
        if (s == null) return 0;
        int n = 0;
        for (String k : s.getKeys(false)) if (s.getBoolean(k + ".premium", false)) n++;
        return n;
    }

    public int playerCount() {
        ConfigurationSection s = cfg.getConfigurationSection("players");
        return s == null ? 0 : s.getKeys(false).size();
    }
}
