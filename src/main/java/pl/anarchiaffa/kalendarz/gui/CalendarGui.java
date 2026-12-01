package pl.anarchiaffa.kalendarz.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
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

/**
 * GUI gracza. Uklad: dni 1-7 / 8-14 / 15-21 w rzedach 2-4, dni 22-24 wysrodkowane w rzedzie 5,
 * bariera (zamknij) na srodku dolu, w prawym dolnym rogu przycisk zamiany kalendarza.
 * Kalendarz Premium mozna ogladac bez karnetu (podglad + przedmiot zakupu na gorze).
 */
public final class CalendarGui implements Listener {
    public static final class Holder implements InventoryHolder {
        public final CalType type;
        public final boolean preview;
        public Inventory inv;
        Holder(CalType type, boolean preview) { this.type = type; this.preview = preview; }
        @Override public Inventory getInventory() { return inv; }
    }

    public static final class MailHolder implements InventoryHolder {
        public Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final int TOP_CENTER = 4, MAIL = 45, CLOSE = 49, SWAP = 53;

    private final KalendarzPlugin plugin;

    public CalendarGui(KalendarzPlugin plugin) { this.plugin = plugin; }

    /** Dni 1-21: rzedy 1-3, kolumny 1-7. Dni 22-24: rzad 4, kolumny 3-5. */
    public static int slotOf(int day) {
        if (day <= 21) return ((day - 1) / 7 + 1) * 9 + (day - 1) % 7 + 1;
        return 36 + 3 + (day - 22);
    }

    public static int dayOf(int slot) {
        int r = slot / 9, c = slot % 9;
        if (r >= 1 && r <= 3 && c >= 1 && c <= 7) return (r - 1) * 7 + c;
        if (r == 4 && c >= 3 && c <= 5) return 22 + (c - 3);
        return -1;
    }

    // ---------- otwieranie ----------

    public void open(Player p, CalType t) {
        FileConfiguration cfg = plugin.getConfig();
        boolean owned = plugin.service().hasAccess(p, t);
        if (t == CalType.NORMAL && !owned) {
            Util.msg(p, "&cNie masz dostępu do kalendarza.");
            return;
        }
        boolean preview = !owned; // tylko Premium bez karnetu

        Holder h = new Holder(t, preview);
        String title = t == CalType.NORMAL
                ? cfg.getString("gui.title-normal", "&8Kalendarz Adwentowy")
                : cfg.getString("gui.title-premium", "&8Premium Karnet");
        Inventory inv = Bukkit.createInventory(h, 54, Util.raw(title));
        h.inv = inv;

        Material fm = Material.matchMaterial(cfg.getString("gui.filler", ""));
        if (fm != null && !fm.isAir()) {
            ItemStack filler = Util.named(fm, " ", null);
            for (int i = 0; i < 54; i++) inv.setItem(i, filler);
        }

        int total = plugin.service().totalDays();
        for (int d = 1; d <= total; d++) {
            inv.setItem(slotOf(d), preview ? previewItem(t, d, total) : dayItem(p, t, d, total));
        }

        inv.setItem(CLOSE, Util.named(Material.BARRIER, "&cZamknij", null));
        inv.setItem(SWAP, t == CalType.NORMAL
                ? premiumButton(plugin.service().hasAccess(p, CalType.PREMIUM))
                : normalButton());
        inv.setItem(TOP_CENTER, preview ? buyItem() : info(p, t, total));

        int mail = plugin.data().getMailbox(p.getUniqueId()).size();
        if (mail > 0) {
            inv.setItem(MAIL, Util.named(Material.CHEST, "&6Skrzynka odbioru",
                    List.of("&7Przedmioty: &f" + mail, "", "&eKliknij, aby otworzyć")));
        }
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

    private String fill(String line) {
        FileConfiguration c = plugin.getConfig();
        return line.replace("{cena}", c.getString("premium-info.cena", ""))
                .replace("{stara-cena}", c.getString("premium-info.stara-cena", ""))
                .replace("{znizka}", c.getString("premium-info.znizka", ""));
    }

    private List<String> loreFrom(String path) {
        List<String> out = new ArrayList<>();
        for (String l : plugin.getConfig().getStringList(path)) out.add(fill(l));
        return out;
    }

    private ItemStack premiumButton(boolean owned) {
        FileConfiguration c = plugin.getConfig();
        return Util.model(c.getInt("models.tab-premium", 1004),
                c.getString("premium-info.name", "&d&lPremium Karnet"),
                loreFrom(owned ? "premium-info.lore-owned" : "premium-info.lore"));
    }

    private ItemStack buyItem() {
        FileConfiguration c = plugin.getConfig();
        return Util.model(c.getInt("models.tab-premium-active", 1005),
                c.getString("premium-info.name", "&d&lPremium Karnet"), loreFrom("premium-info.lore-buy"));
    }

    private ItemStack normalButton() {
        FileConfiguration c = plugin.getConfig();
        return Util.model(c.getInt("models.tab-normal", 1002),
                c.getString("normal-info.name", "&a&lKalendarz Normalny"), c.getStringList("normal-info.lore"));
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

    private List<String> rewardLore(CalType t, int day) {
        List<String> lore = new ArrayList<>();
        List<ItemStack> items = plugin.rewards().items(t, day);
        List<String> cmds = plugin.rewards().commands(t, day);
        lore.add("&7Nagrody:");
        if (items.isEmpty() && cmds.isEmpty()) lore.add("&8- (brak)");
        for (ItemStack it : items) lore.add("&8- &f" + it.getAmount() + "x " + Util.itemName(it));
        if (!cmds.isEmpty()) lore.add("&8- &7+" + cmds.size() + " bonus" + (cmds.size() == 1 ? "" : "y"));
        return lore;
    }

    /** Podglad Premium bez karnetu: czerwone prezenty z lista nagrod. */
    private ItemStack previewItem(CalType t, int day, int total) {
        List<String> lore = rewardLore(t, day);
        if (day == total) { lore.add(""); lore.add("&6★ Nagroda główna"); }
        lore.add("");
        lore.add("&cWymaga karnetu Premium");
        return Util.model(plugin.getConfig().getInt("models.day-locked", 1009), "&c&lDzień " + day, lore);
    }

    @SuppressWarnings("deprecation")
    private ItemStack dayItem(Player p, CalType t, int day, int total) {
        UUID id = p.getUniqueId();
        CalendarService.State st = plugin.service().state(id, t, day);
        if (st == CalendarService.State.LOCKED) {
            return Util.model(plugin.getConfig().getInt("models.day-locked", 1009), "&c&lDzień " + day,
                    List.of("&7Prezent jeszcze nieodebrany", "&8Zablokowane"));
        }

        List<String> lore = rewardLore(t, day);
        if (day == total) { lore.add(""); lore.add("&6★ Nagroda główna"); }
        lore.add("");

        String name;
        int cmd;
        switch (st) {
            case COLLECTED -> {
                name = "&a&lDzień " + day + " &7(odebrany)";
                cmd = plugin.getConfig().getInt("models.day-collected", 1006);
                lore.add("&aJuż odebrano");
            }
            case READY -> {
                name = "&e&lDzień " + day + " &7- do odebrania";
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
        if (icon != null) {
            ItemStack out = icon.clone();
            out.setAmount(1);
            ItemMeta m = out.getItemMeta();
            m.displayName(Util.c(name));
            m.lore(Util.c(lore));
            out.setItemMeta(m);
            return out;
        }
        return Util.model(cmd, name, lore);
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

        if (slot == CLOSE) { Bukkit.getScheduler().runTask(plugin, () -> p.closeInventory()); return; }
        if (slot == SWAP) {
            open(p, h.type == CalType.NORMAL ? CalType.PREMIUM : CalType.NORMAL);
            return;
        }
        if (slot == MAIL && !plugin.data().getMailbox(p.getUniqueId()).isEmpty()) { openMail(p); return; }
        if (slot == TOP_CENTER && h.preview) { purchase(p); return; }

        int day = dayOf(slot);
        if (day < 1 || day > plugin.service().totalDays()) return;

        if (h.preview) {
            Util.msg(p, "&cTen kalendarz wymaga karnetu Premium.");
            return;
        }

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

    /** Klik w przedmiot zakupu Premium: komenda gracza / komenda konsoli / sama wiadomosc (config: premium-info). */
    private void purchase(Player p) {
        FileConfiguration c = plugin.getConfig();
        String pc = c.getString("premium-info.purchase-command", "");
        String cc = c.getString("premium-info.purchase-console-command", "");
        if (pc.isBlank() && cc.isBlank()) {
            Util.msg(p, c.getString("premium-info.purchase-message", "&7Karnet Premium kupisz w sklepie serwera."));
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            p.closeInventory();
            if (!pc.isBlank()) Bukkit.dispatchCommand(p, pc.replace("{player}", p.getName()).replaceFirst("^/", ""));
            if (!cc.isBlank()) Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    cc.replace("{player}", p.getName()).replaceFirst("^/", ""));
        });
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
