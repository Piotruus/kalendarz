package pl.anarchiaffa.kalendarz.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import pl.anarchiaffa.kalendarz.CalType;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

import java.util.ArrayList;
import java.util.List;

/** Edytor administratora: wybor dnia i swobodne wkladanie itemow nagrod. */
public final class EditorGui implements Listener {
    public static final class SelectHolder implements InventoryHolder {
        public final CalType type;
        public Inventory inv;
        SelectHolder(CalType type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    public static final class DayHolder implements InventoryHolder {
        public final CalType type;
        public final int day;
        public Inventory inv;
        DayHolder(CalType type, int day) { this.type = type; this.day = day; }
        @Override public Inventory getInventory() { return inv; }
    }

    private static final int ITEM_SLOTS = 27;
    private static final int BACK = 36, CMDS = 38, ICON = 40, CLEAR = 42, SAVE = 44;

    private final KalendarzPlugin plugin;

    public EditorGui(KalendarzPlugin plugin) { this.plugin = plugin; }

    // ---------- wybor dnia ----------

    public void openSelect(Player p, CalType t) {
        SelectHolder h = new SelectHolder(t);
        Inventory inv = Bukkit.createInventory(h, 54, Util.raw("&8Edytor kalendarza - " + t.label()));
        h.inv = inv;
        ItemStack filler = Util.named(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < 54; i++) inv.setItem(i, filler);

        int total = plugin.service().totalDays();
        for (int d = 1; d <= total; d++) {
            boolean empty = plugin.rewards().isEmpty(t, d);
            List<String> lore = new ArrayList<>();
            lore.add("&7Itemy: &f" + plugin.rewards().items(t, d).size());
            lore.add("&7Komendy: &f" + plugin.rewards().commands(t, d).size());
            lore.add("");
            lore.add("&eKliknij, aby edytować");
            inv.setItem(CalendarGui.slotOf(d), Util.named(empty ? Material.PAPER : Material.CHEST,
                    (empty ? "&7" : "&a") + "Dzień " + d + (empty ? " &8(pusty)" : ""), lore));
        }
        inv.setItem(48, Util.model(t == CalType.NORMAL ? 1003 : 1002, "&a&lEdytuj: Normalny", List.of("&7Kliknij, aby przełączyć")));
        inv.setItem(50, Util.model(t == CalType.PREMIUM ? 1005 : 1004, "&d&lEdytuj: Premium", List.of("&7Kliknij, aby przełączyć")));
        inv.setItem(49, Util.named(Material.BOOK, "&e&lEdytor kalendarza",
                List.of("&7Wybierz dzień i włóż nagrody.", "&7Komendy: &f/kalendarzadmin komenda ..."))); 
        p.openInventory(inv);
    }

    // ---------- edytor dnia ----------

    public void openDay(Player p, CalType t, int day) {
        DayHolder h = new DayHolder(t, day);
        Inventory inv = Bukkit.createInventory(h, 45, Util.raw("&8Dzień " + day + " - " + t.label()));
        h.inv = inv;

        List<ItemStack> items = plugin.rewards().items(t, day);
        for (int i = 0; i < Math.min(ITEM_SLOTS, items.size()); i++) inv.setItem(i, items.get(i));

        renderControls(inv, t, day);
        p.openInventory(inv);
    }

    private void renderControls(Inventory inv, CalType t, int day) {
        ItemStack filler = Util.named(Material.GRAY_STAINED_GLASS_PANE, " ", null);
        for (int i = ITEM_SLOTS; i < 45; i++) inv.setItem(i, filler);

        inv.setItem(BACK, Util.named(Material.BARRIER, "&cPowrót", List.of("&7Zapisuje i wraca do listy dni")));

        List<String> cmdLore = new ArrayList<>();
        List<String> cmds = plugin.rewards().commands(t, day);
        if (cmds.isEmpty()) cmdLore.add("&8(brak komend)");
        for (int i = 0; i < cmds.size(); i++) cmdLore.add("&7" + (i + 1) + ". &f" + cmds.get(i));
        cmdLore.add("");
        cmdLore.add("&eDodaj: &f/kalendarzadmin komenda dodaj " + t.key() + " " + day + " <komenda>");
        cmdLore.add("&7W komendzie użyj &f{player}");
        inv.setItem(CMDS, Util.named(Material.COMMAND_BLOCK, "&6Komendy nagrody", cmdLore));

        ItemStack icon = plugin.rewards().icon(t, day);
        if (icon != null) {
            ItemStack show = icon.clone();
            show.setAmount(1);
            var m = show.getItemMeta();
            m.lore(Util.c(List.of("&7Ikona dnia w GUI gracza", "&eKliknij z innym itemem na kursorze,", "&eaby zmienić ikonę")));
            show.setItemMeta(m);
            inv.setItem(ICON, show);
        } else {
            inv.setItem(ICON, Util.named(Material.ITEM_FRAME, "&bIkona dnia",
                    List.of("&7Domyślnie: model z texture packa", "&eKliknij z itemem na kursorze,", "&eaby ustawić własną ikonę")));
        }

        inv.setItem(CLEAR, Util.named(Material.TNT, "&4Wyczyść dzień", List.of("&7Usuwa itemy, komendy i ikonę")));
        inv.setItem(SAVE, Util.named(Material.LIME_DYE, "&aZapisz i zamknij", null));
    }

    private void saveItems(DayHolder h) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < ITEM_SLOTS; i++) {
            ItemStack it = h.inv.getItem(i);
            if (it != null && it.getType() != Material.AIR) items.add(it.clone());
        }
        plugin.rewards().setItems(h.type, h.day, items);
    }

    // ---------- zdarzenia ----------

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder holder = e.getView().getTopInventory().getHolder();
        if (holder instanceof SelectHolder) { e.setCancelled(true); return; }
        if (holder instanceof DayHolder) {
            for (int raw : e.getRawSlots()) {
                if (raw >= ITEM_SLOTS && raw < 45) { e.setCancelled(true); return; }
            }
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();
        if (!(e.getWhoClicked() instanceof Player p)) return;

        if (holder instanceof SelectHolder sh) {
            e.setCancelled(true);
            if (e.getClickedInventory() != top) return;
            int slot = e.getRawSlot();
            if (slot == 48) { openSelect(p, CalType.NORMAL); return; }
            if (slot == 50) { openSelect(p, CalType.PREMIUM); return; }
            int day = CalendarGui.dayOf(slot);
            if (day >= 1 && day <= plugin.service().totalDays()) openDay(p, sh.type, day);
            return;
        }

        if (holder instanceof DayHolder dh) {
            int slot = e.getRawSlot();
            boolean inTop = e.getClickedInventory() == top;

            // shift-klik z ekwipunku gracza: wrzuc recznie tylko w sloty nagrod
            if (!inTop && e.isShiftClick()) {
                e.setCancelled(true);
                ItemStack cur = e.getCurrentItem();
                if (cur == null || cur.getType() == Material.AIR) return;
                for (int i = 0; i < ITEM_SLOTS; i++) {
                    ItemStack s = top.getItem(i);
                    if (s == null || s.getType() == Material.AIR) {
                        top.setItem(i, cur.clone());
                        e.setCurrentItem(null);
                        return;
                    }
                }
                Util.msg(p, "&cBrak wolnych slotów w tym dniu.");
                return;
            }
            if (!inTop) return;
            if (slot < ITEM_SLOTS) return; // swobodne wkladanie/wyjmowanie

            e.setCancelled(true);
            switch (slot) {
                case BACK -> {
                    saveItems(dh);
                    Bukkit.getScheduler().runTask(plugin, () -> openSelect(p, dh.type));
                }
                case SAVE -> {
                    saveItems(dh);
                    Bukkit.getScheduler().runTask(plugin, () -> p.closeInventory());
                    Util.msg(p, "&aZapisano dzień &f" + dh.day + " &7(" + dh.type.label() + ")&a.");
                }
                case CLEAR -> {
                    for (int i = 0; i < ITEM_SLOTS; i++) top.setItem(i, null);
                    plugin.rewards().clear(dh.type, dh.day);
                    renderControls(top, dh.type, dh.day);
                    Util.msg(p, "&cWyczyszczono dzień &f" + dh.day + "&c.");
                }
                case ICON -> {
                    ItemStack cursor = e.getCursor();
                    if (cursor != null && cursor.getType() != Material.AIR) {
                        ItemStack ic = cursor.clone();
                        ic.setAmount(1);
                        plugin.rewards().setIcon(dh.type, dh.day, ic);
                        renderControls(top, dh.type, dh.day);
                        Util.msg(p, "&aUstawiono ikonę dnia &f" + dh.day + "&a.");
                    }
                }
                default -> { }
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof DayHolder dh) saveItems(dh);
    }
}
