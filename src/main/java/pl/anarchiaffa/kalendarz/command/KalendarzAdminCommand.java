package pl.anarchiaffa.kalendarz.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pl.anarchiaffa.kalendarz.CalType;
import pl.anarchiaffa.kalendarz.CalendarService;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** /kalendarzadmin - wszystkie komendy administratora kalendarza i bona. */
public final class KalendarzAdminCommand implements CommandExecutor, TabCompleter {
    private final KalendarzPlugin plugin;

    public KalendarzAdminCommand(KalendarzPlugin plugin) { this.plugin = plugin; }

    private static final List<String> SUB = List.of(
            "help", "edytor", "dzien", "komenda", "ikona", "kopiuj", "reset-dnia", "podglad",
            "bon", "premium", "gracz", "resetuj", "ustaw", "skrzynka", "reload", "info");

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("kalendarz.admin")) {
            Util.msg(s, "&cBrak uprawnień.");
            return true;
        }
        if (a.length == 0 || a[0].equalsIgnoreCase("help")) { help(s); return true; }

        switch (a[0].toLowerCase()) {
            case "edytor" -> {
                Player p = player(s);
                if (p == null) return true;
                CalType t = a.length > 1 ? CalType.parse(a[1]) : CalType.NORMAL;
                plugin.editor().openSelect(p, t == null ? CalType.NORMAL : t);
            }
            case "dzien" -> {
                Player p = player(s);
                if (p == null) return true;
                CalType t = a.length > 1 ? CalType.parse(a[1]) : null;
                Integer d = a.length > 2 ? day(a[2]) : null;
                if (t == null || d == null) { usage(s, "/kalendarzadmin dzien <normal|premium> <dzień>"); return true; }
                plugin.editor().openDay(p, t, d);
            }
            case "komenda" -> komenda(s, a);
            case "ikona" -> ikona(s, a);
            case "kopiuj" -> {
                if (a.length < 5) { usage(s, "/kalendarzadmin kopiuj <typ> <dzień> <typ docelowy> <dzień docelowy>"); return true; }
                CalType f = CalType.parse(a[1]), t = CalType.parse(a[3]);
                Integer fd = day(a[2]), td = day(a[4]);
                if (f == null || t == null || fd == null || td == null) { usage(s, "/kalendarzadmin kopiuj <typ> <dzień> <typ> <dzień>"); return true; }
                plugin.rewards().copy(f, fd, t, td);
                Util.msg(s, "&aSkopiowano &f" + f.label() + " dzień " + fd + " &7-> &f" + t.label() + " dzień " + td + "&a.");
            }
            case "reset-dnia" -> {
                CalType t = a.length > 1 ? CalType.parse(a[1]) : null;
                Integer d = a.length > 2 ? day(a[2]) : null;
                if (t == null || d == null) { usage(s, "/kalendarzadmin reset-dnia <typ> <dzień>"); return true; }
                plugin.rewards().clear(t, d);
                Util.msg(s, "&aWyczyszczono nagrody: &f" + t.label() + " dzień " + d + "&a.");
            }
            case "podglad" -> {
                CalType t = a.length > 1 ? CalType.parse(a[1]) : null;
                Integer d = a.length > 2 ? day(a[2]) : null;
                if (t == null || d == null) { usage(s, "/kalendarzadmin podglad <typ> <dzień>"); return true; }
                Util.msg(s, "&6" + t.label() + " - dzień " + d + ":");
                for (ItemStack it : plugin.rewards().items(t, d)) Util.msg(s, "&8- &f" + it.getAmount() + "x " + Util.itemName(it));
                for (String c : plugin.rewards().commands(t, d)) Util.msg(s, "&8- &7cmd: &f" + c);
                if (plugin.rewards().isEmpty(t, d)) Util.msg(s, "&8(pusto)");
            }
            case "bon" -> bon(s, a);
            case "premium" -> premium(s, a);
            case "gracz" -> gracz(s, a);
            case "resetuj" -> resetuj(s, a);
            case "ustaw" -> ustaw(s, a);
            case "skrzynka" -> {
                if (a.length < 3 || !a[1].equalsIgnoreCase("wyczysc")) { usage(s, "/kalendarzadmin skrzynka wyczysc <gracz>"); return true; }
                OfflinePlayer op = off(a[2]);
                plugin.data().setMailbox(op.getUniqueId(), new ArrayList<>());
                plugin.data().save();
                Util.msg(s, "&aWyczyszczono skrzynkę gracza &f" + a[2] + "&a.");
            }
            case "reload" -> {
                plugin.reloadAll();
                Util.msg(s, "&aPrzeładowano config, nagrody, dane i konfigurację bossa.");
            }
            case "info" -> {
                Util.msg(s, "&6Graczy w bazie: &f" + plugin.data().playerCount()
                        + " &7| Premium z bona: &f" + plugin.data().premiumCount()
                        + " &7| Dni: &f" + plugin.service().totalDays()
                        + " &7| Cooldown: &f" + plugin.getConfig().getDouble("cooldown-hours", 24) + "h"
                        + " &7| Boss aktywny: &f" + plugin.boss().isActive());
            }
            default -> help(s);
        }
        return true;
    }

    // ---------- podkomendy ----------

    private void komenda(CommandSender s, String[] a) {
        if (a.length < 4) {
            usage(s, "/kalendarzadmin komenda <dodaj|lista|usun|wyczysc> <typ> <dzień> [komenda/numer]");
            return;
        }
        String op = a[1].toLowerCase();
        CalType t = CalType.parse(a[2]);
        Integer d = day(a[3]);
        if (t == null || d == null) { usage(s, "/kalendarzadmin komenda " + op + " <normal|premium> <dzień> ..."); return; }
        List<String> cmds = plugin.rewards().commands(t, d);
        switch (op) {
            case "dodaj" -> {
                if (a.length < 5) { usage(s, "/kalendarzadmin komenda dodaj <typ> <dzień> <komenda z {player}>"); return; }
                String c = String.join(" ", Arrays.copyOfRange(a, 4, a.length));
                cmds.add(c);
                plugin.rewards().setCommands(t, d, cmds);
                Util.msg(s, "&aDodano komendę: &f" + c);
            }
            case "lista" -> {
                if (cmds.isEmpty()) Util.msg(s, "&8(brak komend)");
                for (int i = 0; i < cmds.size(); i++) Util.msg(s, "&7" + (i + 1) + ". &f" + cmds.get(i));
            }
            case "usun" -> {
                Integer n = a.length > 4 ? Util.parseInt(a[4]) : null;
                if (n == null || n < 1 || n > cmds.size()) { usage(s, "/kalendarzadmin komenda usun <typ> <dzień> <numer z listy>"); return; }
                String removed = cmds.remove(n - 1);
                plugin.rewards().setCommands(t, d, cmds);
                Util.msg(s, "&aUsunięto: &f" + removed);
            }
            case "wyczysc" -> {
                plugin.rewards().setCommands(t, d, new ArrayList<>());
                Util.msg(s, "&aUsunięto wszystkie komendy z dnia &f" + d + "&a.");
            }
            default -> usage(s, "/kalendarzadmin komenda <dodaj|lista|usun|wyczysc> ...");
        }
    }

    private void ikona(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return;
        CalType t = a.length > 1 ? CalType.parse(a[1]) : null;
        Integer d = a.length > 2 ? day(a[2]) : null;
        if (t == null || d == null) { usage(s, "/kalendarzadmin ikona <typ> <dzień> [usun]  (item w ręce)"); return; }
        if (a.length > 3 && a[3].equalsIgnoreCase("usun")) {
            plugin.rewards().setIcon(t, d, null);
            Util.msg(s, "&aUsunięto ikonę dnia &f" + d + "&a.");
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) { Util.msg(s, "&cWeź item do ręki."); return; }
        ItemStack ic = hand.clone();
        ic.setAmount(1);
        plugin.rewards().setIcon(t, d, ic);
        Util.msg(s, "&aUstawiono ikonę: &f" + t.label() + " dzień " + d + "&a.");
    }

    private void bon(CommandSender s, String[] a) {
        if (a.length < 2) { usage(s, "/kalendarzadmin bon <give|info> ..."); return; }
        if (a[1].equalsIgnoreCase("info")) {
            Util.msg(s, "&6Graczy z Premium z bona: &f" + plugin.data().premiumCount());
            return;
        }
        if (!a[1].equalsIgnoreCase("give") || a.length < 3) { usage(s, "/kalendarzadmin bon give <gracz|all> [ilość]"); return; }
        int amount = a.length > 3 && Util.parseInt(a[3]) != null ? Math.max(1, Util.parseInt(a[3])) : 1;
        if (a[2].equalsIgnoreCase("all")) {
            for (Player p : Bukkit.getOnlinePlayers()) giveVoucher(p, amount);
            Util.msg(s, "&aDano bon wszystkim graczom online (&f" + amount + "x&a).");
            return;
        }
        Player target = Bukkit.getPlayerExact(a[2]);
        if (target == null) { Util.msg(s, "&cGracz offline lub nie istnieje."); return; }
        giveVoucher(target, amount);
        Util.msg(s, "&aDano &f" + amount + "x &aZłota Gwiazda Adwentu graczowi &f" + target.getName() + "&a.");
    }

    private void giveVoucher(Player p, int amount) {
        var left = p.getInventory().addItem(plugin.voucher().create(amount));
        for (ItemStack it : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), it);
        Util.msg(p, "&6Otrzymałeś bon: &eZłota Gwiazda Adwentu&6. Kliknij PPM, aby aktywować Premium.");
    }

    private void premium(CommandSender s, String[] a) {
        if (a.length < 3) { usage(s, "/kalendarzadmin premium <nadaj|zabierz|sprawdz> <gracz>"); return; }
        OfflinePlayer op = off(a[2]);
        UUID id = op.getUniqueId();
        switch (a[1].toLowerCase()) {
            case "nadaj" -> { plugin.data().setVoucherPremium(id, true); plugin.data().save(); Util.msg(s, "&aNadano Premium: &f" + a[2]); }
            case "zabierz" -> { plugin.data().setVoucherPremium(id, false); plugin.data().save(); Util.msg(s, "&aZabrano Premium (z bona/nadania): &f" + a[2]); }
            case "sprawdz" -> Util.msg(s, "&6" + a[2] + " &7- Premium z bona: &f" + plugin.data().hasVoucherPremium(id));
            default -> usage(s, "/kalendarzadmin premium <nadaj|zabierz|sprawdz> <gracz>");
        }
    }

    private void gracz(CommandSender s, String[] a) {
        if (a.length < 3) { usage(s, "/kalendarzadmin gracz <info|reset|ustaw|cooldown|odbierz> <gracz> ..."); return; }
        String op = a[1].toLowerCase();
        OfflinePlayer off = off(a[2]);
        UUID id = off.getUniqueId();
        switch (op) {
            case "info" -> {
                for (CalType t : CalType.values()) {
                    int day = plugin.data().getDay(id, t);
                    Util.msg(s, "&6" + t.label() + ": &fdzień " + day + "/" + plugin.service().totalDays()
                            + " &7| do odbioru za: &f" + Util.duration(plugin.service().remaining(id, t)));
                }
                Util.msg(s, "&6Premium z bona: &f" + plugin.data().hasVoucherPremium(id)
                        + " &7| Skrzynka: &f" + plugin.data().getMailbox(id).size() + " itemów");
            }
            case "reset" -> {
                CalType t = a.length > 3 ? CalType.parse(a[3]) : null;
                plugin.data().resetPlayer(id, t);
                plugin.data().save();
                Util.msg(s, "&aZresetowano postęp gracza &f" + a[2] + (t == null ? " &7(oba kalendarze)" : " &7(" + t.label() + ")") + "&a.");
            }
            case "ustaw" -> {
                CalType t = a.length > 3 ? CalType.parse(a[3]) : null;
                Integer n = a.length > 4 ? Util.parseInt(a[4]) : null;
                if (t == null || n == null || n < 0 || n > plugin.service().totalDays()) {
                    usage(s, "/kalendarzadmin gracz ustaw <gracz> <typ> <0-" + plugin.service().totalDays() + ">");
                    return;
                }
                plugin.data().setDay(id, t, n);
                plugin.data().save();
                Util.msg(s, "&aUstawiono odebrane dni: &f" + a[2] + " " + t.label() + " = " + n);
            }
            case "cooldown" -> {
                CalType t = a.length > 3 ? CalType.parse(a[3]) : null;
                for (CalType c : CalType.values()) {
                    if (t == null || t == c) plugin.data().setLast(id, c, 0L);
                }
                plugin.data().save();
                Util.msg(s, "&aZresetowano cooldown gracza &f" + a[2] + "&a.");
            }
            case "odbierz" -> {
                Player p = Bukkit.getPlayerExact(a[2]);
                CalType t = a.length > 3 ? CalType.parse(a[3]) : null;
                if (p == null || t == null) { usage(s, "/kalendarzadmin gracz odbierz <gracz online> <typ>"); return; }
                CalendarService.Result r = plugin.service().claim(p, t, true);
                Util.msg(s, r == CalendarService.Result.OK
                        ? "&aWymuszono odbiór dla &f" + p.getName() + "&a."
                        : "&cNie można (wynik: " + r + ").");
            }
            default -> usage(s, "/kalendarzadmin gracz <info|reset|ustaw|cooldown|odbierz> <gracz> ...");
        }
    }

    private void resetuj(CommandSender s, String[] a) {
        if (a.length < 2) {
            usage(s, "/kalendarzadmin resetuj <gracz|wszyscy> [normal|premium|oba] [dzień|wszystkie] [potwierdz]");
            return;
        }
        boolean all = a[1].equalsIgnoreCase("wszyscy");
        List<String> rest = new ArrayList<>(Arrays.asList(a).subList(2, a.length));
        boolean confirm = rest.removeIf(x -> x.equalsIgnoreCase("potwierdz"));
        CalType type = null;
        Integer day = null;
        for (String x : rest) {
            if (x.equalsIgnoreCase("oba") || x.equalsIgnoreCase("wszystkie")) continue;
            CalType ct = CalType.parse(x);
            if (ct != null) { type = ct; continue; }
            Integer d = day(x);
            if (d != null) { day = d; continue; }
            usage(s, "/kalendarzadmin resetuj <gracz|wszyscy> [normal|premium|oba] [dzień 1-" + plugin.service().totalDays() + "|wszystkie] [potwierdz]");
            return;
        }

        List<UUID> ids = new ArrayList<>();
        if (all) {
            for (String k : plugin.data().playerKeys()) {
                try { ids.add(UUID.fromString(k)); } catch (IllegalArgumentException ignored) { }
            }
        } else {
            ids.add(off(a[1]).getUniqueId());
        }

        String what = (type == null ? "oba kalendarze" : type.label())
                + (day == null ? ", wszystkie dni" : ", od dnia " + day + " wzwyż");
        if (all && !confirm) {
            Util.msg(s, "&eTo zresetuje odbiór dla &f" + ids.size() + " &egraczy (" + what + ").");
            Util.msg(s, "&eAby potwierdzić wpisz: &f/kalendarzadmin resetuj wszyscy "
                    + String.join(" ", rest) + (rest.isEmpty() ? "" : " ") + "potwierdz");
            return;
        }

        for (UUID id : ids) {
            for (CalType c : CalType.values()) {
                if (type != null && type != c) continue;
                if (day == null) plugin.data().resetPlayer(id, c);
                else plugin.data().resetFromDay(id, c, day);
            }
        }
        plugin.data().save();
        Util.msg(s, "&aZresetowano odbiór: &f" + (all ? ids.size() + " graczy" : a[1]) + " &7(" + what + ")&a.");
    }

    private void ustaw(CommandSender s, String[] a) {
        if (a.length < 3) { usage(s, "/kalendarzadmin ustaw <cooldown|dni|premium-perm> <wartość>"); return; }
        switch (a[1].toLowerCase()) {
            case "cooldown" -> {
                Double v = Util.parseDouble(a[2]);
                if (v == null || v < 0) { usage(s, "/kalendarzadmin ustaw cooldown <godziny>"); return; }
                plugin.getConfig().set("cooldown-hours", v);
            }
            case "dni" -> {
                Integer v = Util.parseInt(a[2]);
                if (v == null || v < 1 || v > 24) { usage(s, "/kalendarzadmin ustaw dni <1-24>"); return; }
                plugin.getConfig().set("total-days", v);
            }
            case "premium-perm" -> plugin.getConfig().set("premium-permission", a[2]);
            default -> { usage(s, "/kalendarzadmin ustaw <cooldown|dni|premium-perm> <wartość>"); return; }
        }
        plugin.saveConfig();
        Util.msg(s, "&aZapisano ustawienie &f" + a[1] + " = " + a[2]);
    }

    private void help(CommandSender s) {
        String[] lines = {
                "&6&l=== Kalendarz Adwentowy - administracja ===",
                "&e/kalendarzadmin edytor [typ] &7- edytor GUI (wybór dni)",
                "&e/kalendarzadmin dzien <typ> <dzień> &7- edytor jednego dnia",
                "&e/kalendarzadmin komenda <dodaj|lista|usun|wyczysc> <typ> <dzień> ...",
                "&e/kalendarzadmin ikona <typ> <dzień> [usun] &7- ikona z itemu w ręce",
                "&e/kalendarzadmin kopiuj <typ> <dzień> <typ> <dzień>",
                "&e/kalendarzadmin reset-dnia <typ> <dzień>",
                "&e/kalendarzadmin podglad <typ> <dzień>",
                "&e/kalendarzadmin bon give <gracz|all> [ilość] &7| &ebon info",
                "&e/kalendarzadmin premium <nadaj|zabierz|sprawdz> <gracz>",
                "&e/kalendarzadmin gracz info|reset|ustaw|cooldown|odbierz <gracz> ...",
                "&e/kalendarzadmin resetuj <gracz|wszyscy> [typ|oba] [dzień|wszystkie] [potwierdz] &7- reset odbioru",
                "&e/kalendarzadmin ustaw <cooldown|dni|premium-perm> <wartość>",
                "&e/kalendarzadmin skrzynka wyczysc <gracz>",
                "&e/kalendarzadmin reload &7| &einfo",
                "&7Typ: &fnormal &7lub &fpremium&7. Boss: &f/bossadmin help"
        };
        for (String l : lines) s.sendMessage(Util.raw(l));
    }

    // ---------- pomocnicze ----------

    private Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        Util.msg(s, "&cTa komenda tylko dla graczy.");
        return null;
    }

    private Integer day(String s) {
        Integer d = Util.parseInt(s);
        return d != null && d >= 1 && d <= plugin.service().totalDays() ? d : null;
    }

    private void usage(CommandSender s, String text) { Util.msg(s, "&cUżycie: &f" + text); }

    @SuppressWarnings("deprecation")
    private OfflinePlayer off(String name) {
        Player p = Bukkit.getPlayerExact(name);
        return p != null ? p : Bukkit.getOfflinePlayer(name);
    }

    // ---------- tab complete ----------

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("kalendarz.admin")) return List.of();
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            out.addAll(SUB);
        } else if (a.length == 2) {
            switch (a[0].toLowerCase()) {
                case "edytor", "dzien", "ikona", "kopiuj", "reset-dnia", "podglad" -> out.addAll(List.of("normal", "premium"));
                case "komenda" -> out.addAll(List.of("dodaj", "lista", "usun", "wyczysc"));
                case "bon" -> out.addAll(List.of("give", "info"));
                case "premium" -> out.addAll(List.of("nadaj", "zabierz", "sprawdz"));
                case "gracz" -> out.addAll(List.of("info", "reset", "ustaw", "cooldown", "odbierz"));
                case "resetuj" -> { out.add("wszyscy"); Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName())); }
                case "ustaw" -> out.addAll(List.of("cooldown", "dni", "premium-perm"));
                case "skrzynka" -> out.add("wyczysc");
                default -> { }
            }
        } else if (a.length == 3) {
            switch (a[0].toLowerCase()) {
                case "komenda" -> out.addAll(List.of("normal", "premium"));
                case "bon" -> { out.add("all"); Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName())); }
                case "premium", "gracz", "skrzynka" -> Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                default -> { }
            }
        } else if (a.length == 4 && a[0].equalsIgnoreCase("gracz")) {
            out.addAll(List.of("normal", "premium"));
        }
        if (a[0].equalsIgnoreCase("resetuj") && a.length >= 3) {
            out.addAll(List.of("normal", "premium", "oba", "wszystkie", "potwierdz"));
        }
        String last = a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
