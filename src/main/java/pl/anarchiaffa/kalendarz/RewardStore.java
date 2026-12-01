package pl.anarchiaffa.kalendarz;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Nagrody dni kalendarza (rewards.yml): itemy, komendy, ikona. */
public final class RewardStore {
    private final KalendarzPlugin plugin;
    private final File file;
    private YamlConfiguration cfg;

    public RewardStore(KalendarzPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "rewards.yml");
        reload();
    }

    public void reload() { cfg = YamlConfiguration.loadConfiguration(file); }

    public void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Nie udalo sie zapisac rewards.yml: " + e.getMessage());
        }
    }

    private String path(CalType t, int day) { return t.key() + "." + day; }

    public List<ItemStack> items(CalType t, int day) {
        List<ItemStack> out = new ArrayList<>();
        List<?> raw = cfg.getList(path(t, day) + ".items");
        if (raw != null) for (Object o : raw) if (o instanceof ItemStack it) out.add(it);
        return out;
    }

    public void setItems(CalType t, int day, List<ItemStack> items) {
        cfg.set(path(t, day) + ".items", items.isEmpty() ? null : items);
        save();
    }

    public List<String> commands(CalType t, int day) { return new ArrayList<>(cfg.getStringList(path(t, day) + ".commands")); }

    public void setCommands(CalType t, int day, List<String> cmds) {
        cfg.set(path(t, day) + ".commands", cmds.isEmpty() ? null : cmds);
        save();
    }

    public ItemStack icon(CalType t, int day) { return cfg.getItemStack(path(t, day) + ".icon"); }

    public void setIcon(CalType t, int day, ItemStack icon) {
        cfg.set(path(t, day) + ".icon", icon);
        save();
    }

    public void clear(CalType t, int day) {
        cfg.set(path(t, day), null);
        save();
    }

    public boolean isEmpty(CalType t, int day) {
        return items(t, day).isEmpty() && commands(t, day).isEmpty();
    }

    public void copy(CalType from, int fromDay, CalType to, int toDay) {
        List<ItemStack> its = new ArrayList<>();
        for (ItemStack i : items(from, fromDay)) its.add(i.clone());
        ItemStack ic = icon(from, fromDay);
        cfg.set(path(to, toDay), null);
        cfg.set(path(to, toDay) + ".items", its.isEmpty() ? null : its);
        List<String> cmds = commands(from, fromDay);
        cfg.set(path(to, toDay) + ".commands", cmds.isEmpty() ? null : cmds);
        cfg.set(path(to, toDay) + ".icon", ic == null ? null : ic.clone());
        save();
    }
}
