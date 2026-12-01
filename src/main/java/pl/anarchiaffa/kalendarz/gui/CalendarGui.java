package pl.anarchiaffa.kalendarz.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import pl.anarchiaffa.kalendarz.CalType;
import pl.anarchiaffa.kalendarz.CalendarService;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** GUI gracza: "Kalendarz Adwentowy" (Normalny / Premium) + skrzynka odbioru. */
public final class CalendarGui implements Listener {
    public static final class Holder implements InventoryHolder {
        public final CalType type;
        public Inventory inv;
        Holder(CalType type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    public static final class MailHolder implements InventoryHolder {
        public Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final int TAB_NORMAL = 48, TAB_PREMIUM = 50, INFO = 49, MAIL = 45;

    private final KalendarzPlugin plugin;

    public CalendarGui(KalendarzPlugin plugin) { this.plugin = plugin; }

    public static int slotOf(int day) { return ((day - 1) / 8 + 1) * 9 + (day - 1) % 8; }

    public static int dayOf(int slot) {
        int r = slot / 9, c = slot % 9;
        if (r < 1 || r > 3 || c > 7) return -1;
        return (r - 1) * 8 + c + 1;
    }

    // ---------- otwieranie ----------

    public void open(Player p, CalType t) {
        if (!plugin.service().hasAccess(p, t)) {
            Util.msg(p, t == CalType.PREMIUM
                    ? "&cKalendarz Premium wymaga karnetu. Użyj bona &6Złota Gwiazda Adwentu&c."
                    : "&cNie masz dostępu do kalendarza.");
            return;
        }
        Holder h = new Holder(t);
        Inventory inv = Bukkit.createInventory(h, 54,
                Util.raw(plugin.getConfig().getString("gui.title", "&8Kalendarz Adwentowy")));
        h.inv = inv;

        ItemStack filler = Util.named(Material.BLACK_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < 54; i++) inv.setItem(i, filler);

        int total = plugin.service().totalDays();
        for (int d = 1; d <= total; d++) inv.setItem(slotOf(d), dayItem(p, t, d, total));
        // dni ponad total-days zostaja jako tlo (filler)

        inv.setItem(TAB_NORMAL, tab(p, CalType.NORMAL, t == CalType.NORMAL));
        inv.setItem(TAB_PREMIUM, tab(p, CalType.PREMIUM, t == CalType.PREMIUM));
        inv.setItem(INFO, info(p, t, total));

        int mail = plugin.data().getMailbox(p.getUniqueId()).size();
        inv.setItem(MAIL, Util.named(Material.CHEST, "&6Skrzynka odbioru",
                List.of("&7Przedmioty: &f" + mail, "", "&eKliknij, aby otworzyć")));
        p.openInventory(inv);
    }

    public void openMail(Player p) {
        MailHolder h = new MailHolder();
        Inventory inv = Bukkit.createInventory(h, 54, Util.raw("&8Skrzynka odbioru"));
        h.inv = inv;
        List<ItemStack> list = plugin.data().getMailbox(p.getUniqueId());
        for (int i = 0; i < Math.min(54, list.size()); i++) inv.setItem(i, list.get(i));
        p.openInventory(inv);
    }

    // ---------- itemy ----------

    @SuppressWarnings("deprecation")
    private ItemStack tab(Player p, CalType type, boolean active) {
        boolean normal = type == CalType.NORMAL;
        int cmd = normal
                ? plugin.getConfig().getInt(active ? "models.tab-normal-active" : "models.tab-normal", active ? 1003 : 1002)
                : plugin.getConfig().getInt(active ? "models.tab-premium-active" : "models.tab-premium", active ? 1005 : 1004);
        String name = normal ? "&a&lKalendarz Normalny" : "&d&lKalendarz Premium";
        List<String> lore = new ArrayList<>();
        if (active) lore.add("&7Aktualnie otwarty");
        else if (!plugin.service().hasAccess(p, type)) lore.add("&cWymaga karnetu Premium");
        else lore.add("&eKliknij, aby otworzyć");
        return Util.model(cmd, name, lore);
    }

    private ItemStack info(Player p, CalType t, int total) {
        UUID id = p.getUniqueId();
        int claimed = plugin.data().getDay(id, t);
        List<String> lore = new ArrayList<>();
        lore.add("&7Odebrano: &f" + claimed + "&7/&f" + total);
        if (claimed >= total) {
            lore.add("&6Gratulacje! Masz wszystkie prezenty.");
        } else {
            long rem = plugin.service().remaining(id, t);
            lore.add(rem > 0 ? "&7Następny prezent za: &f" + Util.duration(rem) : "&aMożesz odebrać prezent!");
        }
        return Util.named(Material.CLOCK, "&e&lTwój postęp", lore);
    }

    @SuppressWarnings("deprecation")
    private ItemStack dayItem(Player p, CalType t, int day, int total) {
        UUID id = p.getUniqueId();
        CalendarService.State st = plugin.service().state(id, t, day);
        if (st == CalendarService.State.LOCKED) {
            return Util.model(plugin.getConfig().getInt("models.day-locked", 1009), "&c&lDzień " + day,
                    List.of("&7Prezent jeszcze nieodebrany", "&8Zablokowane"));
        }

        List<String> lore = new ArrayList<>();
        List<ItemStack> items = plugin.rewards().items(t, day);
        List<String> cmds = plugin.rewards().commands(t, day);
        lore.add("&7Nagrody:");
        if (items.isEmpty() && cmds.isEmpty()) lore.add("&8- (brak)");
        for (ItemStack it : items) lore.add("&8- &f" + it.getAmount() + "x " + Util.itemName(it));
        if (!cmds.isEmpty()) lore.add("&8- &7+" + cmds.size() + " bonus" + (cmds.size() == 1 ? "" : "y"));
        if (day == total) { lore.add(""); lore.add("&6★ Nagroda główna"); }
        lore.add("");

        String name;
        int cmd;
        switch (st) {
            case COLLECTED -> {
                name = "&c&lDzień " + day + " &7(odebrany)";
                cmd = plugin.getConfig().getInt("models.day-collected", 1006);
                lore.add("&cJuż odebrano");
            }
            case READY -> {
                name = "&a&lDzień " + day + " &7- do odebrania";
                cmd = plugin.getConfig().getInt("models.day-ready", 1007);
                lore.add("&aKliknij, aby odebrać!");
            }
            default -> {
                name = "&c&lDzień " + day + " &7- następny";
                cmd = plugin.getConfig().getInt("models.day-next", 1008);
                lore.add("&7Odbierzesz za: &f" + Util.duration(plugin.service().remaining(id, t)));
            }
        }

        ItemStack icon = plugin.rewards().icon(t, day);
        ItemStack out;
        if (icon != null) {
            out = icon.clone();
            out.setAmount(1);
            ItemMeta m = out.getItemMeta();
            m.displayName(Util.c(name));
            m.lore(Util.c(lore));
            out.setItemMeta(m);
        } else {
            out = Util.model(cmd, name, lore);
        }
        return out;
    }

    // ---------- zdarzenia ----------

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder h = e.getView().getTopInventory().getHolder();
        if (h instanceof Holder || h instanceof MailHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();
        if (!(holder instanceof Holder) && !(holder instanceof MailHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != top) return;
        int slot = e.getRawSlot();

        if (holder instanceof MailHolder) {
            clickMail(p, slot);
            return;
        }
        Holder h = (Holder) holder;

        if (slot == TAB_NORMAL) { open(p, CalType.NORMAL); return; }
        if (slot == TAB_PREMIUM) { open(p, CalType.PREMIUM); return; }
        if (slot == MAIL) { openMail(p); return; }

        int day = dayOf(slot);
        if (day < 1 || day > plugin.service().totalDays()) return;

        CalendarService.State st = plugin.service().state(p.getUniqueId(), h.type, day);
        if (st == CalendarService.State.READY) {
            CalendarService.Result r = plugin.service().claim(p, h.type, false);
            switch (r) {
                case OK -> {
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
                    Util.msg(p, "&aOdebrano prezent z dnia &f" + day + "&a!");
                    if (day == plugin.service().totalDays()) {
                        Bukkit.broadcast(Util.raw(plugin.prefix() + "&6" + p.getName()
                                + " &7odebrał &6nagrodę główną &7Kalendarza " + h.type.label() + "!"));
                    }
                }
                case COOLDOWN -> Util.msg(p, "&cNastępny prezent za &f"
                        + Util.duration(plugin.service().remaining(p.getUniqueId(), h.type)));
                case DONE -> Util.msg(p, "&6Masz już wszystkie prezenty!");
                case NO_ACCESS -> Util.msg(p, "&cBrak dostępu do tego kalendarza.");
            }
            open(p, h.type);
        } else if (st == CalendarService.State.NEXT) {
            Util.msg(p, "&cNastępny prezent za &f"
                    + Util.duration(plugin.service().remaining(p.getUniqueId(), h.type)));
        }
    }

    private void clickMail(Player p, int slot) {
        List<ItemStack> list = plugin.data().getMailbox(p.getUniqueId());
        if (slot < 0 || slot >= list.size() || slot >= 54) return;
        ItemStack it = list.get(slot);
        if (!p.getInventory().addItem(it.clone()).isEmpty()) {
            Util.msg(p, "&cNie masz miejsca w ekwipunku.");
            return;
        }
        list.remove(slot);
        plugin.data().setMailbox(p.getUniqueId(), list);
        plugin.data().save();
        openMail(p);
    }
}
