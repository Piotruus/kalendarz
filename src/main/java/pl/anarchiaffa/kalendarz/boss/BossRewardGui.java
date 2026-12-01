package pl.anarchiaffa.kalendarz.boss;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

import java.util.ArrayList;
import java.util.List;

/** Swobodne GUI do wkladania itemow nagrod bossa (top1/top2/top3/udzial/ostatni). Zapis przy zamknieciu. */
public final class BossRewardGui implements Listener {
    public static final class Holder implements InventoryHolder {
        public final String key;
        public Inventory inv;
        Holder(String key) { this.key = key; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final KalendarzPlugin plugin;

    public BossRewardGui(KalendarzPlugin plugin) { this.plugin = plugin; }

    public static String label(String key) {
        return switch (key) {
            case "top1" -> "Miejsce 1";
            case "top2" -> "Miejsce 2";
            case "top3" -> "Miejsce 3";
            case "udzial" -> "Udział";
            case "ostatni" -> "Ostatni cios";
            default -> key;
        };
    }

    public void open(Player p, String key) {
        Holder h = new Holder(key);
        Inventory inv = Bukkit.createInventory(h, 27, Util.raw("&8Nagroda bossa: " + label(key)));
        h.inv = inv;
        List<ItemStack> items = plugin.boss().config().rewardItems(key);
        for (int i = 0; i < Math.min(27, items.size()); i++) inv.setItem(i, items.get(i));
        p.openInventory(inv);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack it : h.inv.getContents()) {
            if (it != null && it.getType() != Material.AIR) items.add(it.clone());
        }
        plugin.boss().config().setRewardItems(h.key, items);
        if (e.getPlayer() instanceof Player p) {
            Util.msg(p, "&aZapisano nagrodę bossa: &f" + label(h.key) + " &7(" + items.size() + " itemów)");
        }
    }
}
