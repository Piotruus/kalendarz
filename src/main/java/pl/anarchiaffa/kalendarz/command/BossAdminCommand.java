package pl.anarchiaffa.kalendarz.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;
import pl.anarchiaffa.kalendarz.boss.BossConfig;
import pl.anarchiaffa.kalendarz.boss.BossManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/** /bossadmin - wszystkie komendy administratora bossa. */
public final class BossAdminCommand implements CommandExecutor, TabCompleter {
    private static final Pattern HHMM = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final List<String> NUM_KEYS = List.of(
            "hp", "damage", "speed", "knockback-resistance", "scale", "y-offset", "yaw-offset", "model-cmd",
            "time-limit-min", "countdown-seconds", "phase2", "phase3", "minion-interval", "minion-count",
            "freeze-interval", "freeze-seconds", "icicle-interval", "slam-interval", "slam-radius", "slam-damage",
            "blizzard-radius", "blizzard-damage", "min-damage");
    private static final List<String> INT_KEYS = List.of(
            "model-cmd", "time-limit-min", "countdown-seconds", "minion-interval", "minion-count",
            "freeze-interval", "freeze-seconds", "icicle-interval", "slam-interval");
    private static final List<String> SUB = List.of(
            "help", "panel", "spawn", "kill", "odlicz", "status", "ustaw", "nazwa", "arena", "czas",
            "nagroda", "model", "ochrona", "tp", "reload");

    private final KalendarzPlugin plugin;

    public BossAdminCommand(KalendarzPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("kalendarz.admin")) { Util.msg(s, "&cBrak uprawnień."); return true; }
        BossManager boss = plugin.boss();
        BossConfig c = boss.config();

        if (a.length == 0 || a[0].equalsIgnoreCase("panel")) {
            if (s instanceof Player p) plugin.bossPanel().open(p);
            else help(s);
            return true;
        }

        switch (a[0].toLowerCase()) {
            case "help" -> help(s);
            case "spawn" -> {
                boolean ok;
                if (a.length > 1 && a[1].equalsIgnoreCase("here") && s instanceof Player p) ok = boss.spawn(p.getLocation());
                else ok = boss.spawnAtArena();
                Util.msg(s, ok ? "&aBoss zespawnowany." : "&cNie można zespawnować (boss już jest lub brak areny).");
            }
            case "kill" -> { boss.killBoss(); Util.msg(s, "&aBoss usunięty (bez nagród)."); }
            case "odlicz" -> Util.msg(s, boss.startCountdown() ? "&aRozpoczęto odliczanie." : "&cNie można (boss aktywny, trwa odliczanie lub brak areny).");
            case "status" -> Util.msg(s, "&6Boss: &f" + boss.status());
            case "ustaw" -> ustaw(s, a, c, boss);
            case "nazwa" -> {
                if (a.length < 2) { usage(s, "/bossadmin nazwa <nazwa z kodami &>"); return true; }
                c.set("name", String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
                boss.applyDisplay();
                Util.msg(s, "&aUstawiono nazwę bossa.");
            }
            case "model" -> {
                Integer v = a.length > 1 ? Util.parseInt(a[1]) : null;
                if (v == null) { usage(s, "/bossadmin model <custom_model_data>"); return true; }
                c.set("model-cmd", v);
                boss.applyDisplay();
                Util.msg(s, "&aUstawiono CustomModelData modelu: &f" + v);
            }
            case "arena" -> arena(s, a, c);
            case "czas" -> czas(s, a, c);
            case "nagroda" -> nagroda(s, a, c);
            case "ochrona" -> {
                if (a.length < 3) { usage(s, "/bossadmin ochrona <perly|elytra|bloki> <true|false>"); return true; }
                String key = switch (a[1].toLowerCase()) {
                    case "perly" -> "protect-pearls";
                    case "elytra" -> "protect-elytra";
                    case "bloki" -> "protect-blocks";
                    default -> null;
                };
                if (key == null) { usage(s, "/bossadmin ochrona <perly|elytra|bloki> <true|false>"); return true; }
                c.set(key, Boolean.parseBoolean(a[2]));
                Util.msg(s, "&aUstawiono &f" + key + " = " + Boolean.parseBoolean(a[2]));
            }
            case "tp" -> {
                if (!(s instanceof Player p)) { Util.msg(s, "&cTylko dla graczy."); return true; }
                if (c.arena() == null) Util.msg(s, "&cArena nie jest ustawiona.");
                else p.teleport(c.arena());
            }
            case "reload" -> { boss.reloadConfig(); boss.applyDisplay(); Util.msg(s, "&aPrzeładowano boss.yml."); }
            default -> help(s);
        }
        return true;
    }

    private void ustaw(CommandSender s, String[] a, BossConfig c, BossManager boss) {
        if (a.length < 3 || !NUM_KEYS.contains(a[1].toLowerCase())) {
            usage(s, "/bossadmin ustaw <klucz> <wartość>  (klucze: " + String.join(", ", NUM_KEYS) + ")");
            return;
        }
        String key = a[1].toLowerCase();
        Double v = Util.parseDouble(a[2]);
        if (v == null) { Util.msg(s, "&cWartość musi być liczbą."); return; }
        if (INT_KEYS.contains(key)) c.set(key, (int) Math.round(v)); else c.set(key, v);
        boss.applyDisplay();
        Util.msg(s, "&aUstawiono &f" + key + " = " + a[2] + (boss.isActive() ? " &7(statystyki walki po następnym spawnie)" : ""));
    }

    private void arena(CommandSender s, String[] a, BossConfig c) {
        if (a.length < 2) { usage(s, "/bossadmin arena <ustaw [promień]|promien <n>|info>"); return; }
        switch (a[1].toLowerCase()) {
            case "ustaw" -> {
                if (!(s instanceof Player p)) { Util.msg(s, "&cTylko dla graczy."); return; }
                c.setArena(p.getLocation());
                if (a.length > 2 && Util.parseDouble(a[2]) != null) c.set("arena.radius", Util.parseDouble(a[2]));
                Util.msg(s, "&aUstawiono arenę (środek = Twoja pozycja), promień: &f" + c.radius());
            }
            case "promien" -> {
                Double r = a.length > 2 ? Util.parseDouble(a[2]) : null;
                if (r == null || r < 5) { usage(s, "/bossadmin arena promien <min 5>"); return; }
                c.set("arena.radius", r);
                Util.msg(s, "&aPromień areny: &f" + r);
            }
            case "info" -> {
                var l = c.arena();
                Util.msg(s, l == null ? "&cArena nie jest ustawiona."
                        : "&6Arena: &f" + l.getWorld().getName() + " " + Math.round(l.getX()) + " " + Math.round(l.getY()) + " "
                        + Math.round(l.getZ()) + " &7promień &f" + c.radius());
            }
            default -> usage(s, "/bossadmin arena <ustaw [promień]|promien <n>|info>");
        }
    }

    private void czas(CommandSender s, String[] a, BossConfig c) {
        List<String> times = c.list("spawn-times");
        String op = a.length > 1 ? a[1].toLowerCase() : "lista";
        switch (op) {
            case "lista" -> Util.msg(s, "&6Godziny spawnu: &f" + (times.isEmpty() ? "(brak)" : String.join(", ", times)));
            case "dodaj" -> {
                if (a.length < 3 || !HHMM.matcher(a[2]).matches()) { usage(s, "/bossadmin czas dodaj <HH:mm>"); return; }
                if (!times.contains(a[2])) times.add(a[2]);
                c.set("spawn-times", times);
                Util.msg(s, "&aDodano godzinę &f" + a[2]);
            }
            case "usun" -> {
                if (a.length < 3 || !times.remove(a[2])) { usage(s, "/bossadmin czas usun <HH:mm z listy>"); return; }
                c.set("spawn-times", times);
                Util.msg(s, "&aUsunięto godzinę &f" + a[2]);
            }
            default -> usage(s, "/bossadmin czas <lista|dodaj|usun> [HH:mm]");
        }
    }

    private void nagroda(CommandSender s, String[] a, BossConfig c) {
        if (a.length < 3) {
            usage(s, "/bossadmin nagroda <gui|komenda> ...  (klucze: " + String.join(", ", BossConfig.REWARD_KEYS) + ")");
            return;
        }
        String op = a[1].toLowerCase();
        if (op.equals("gui")) {
            if (!(s instanceof Player p)) { Util.msg(s, "&cTylko dla graczy."); return; }
            if (!BossConfig.REWARD_KEYS.contains(a[2].toLowerCase())) { usage(s, "/bossadmin nagroda gui <" + String.join("|", BossConfig.REWARD_KEYS) + ">"); return; }
            plugin.bossRewardGui().open(p, a[2].toLowerCase());
            return;
        }
        if (!op.equals("komenda") || a.length < 4) {
            usage(s, "/bossadmin nagroda komenda <dodaj|lista|usun|wyczysc> <klucz> [komenda/numer]");
            return;
        }
        String sub = a[2].toLowerCase();
        String key = a[3].toLowerCase();
        if (!BossConfig.REWARD_KEYS.contains(key)) { usage(s, "klucz: " + String.join("|", BossConfig.REWARD_KEYS)); return; }
        List<String> cmds = c.rewardCommands(key);
        switch (sub) {
            case "dodaj" -> {
                if (a.length < 5) { usage(s, "/bossadmin nagroda komenda dodaj <klucz> <komenda z {player}>"); return; }
                String text = String.join(" ", Arrays.copyOfRange(a, 4, a.length));
                cmds.add(text);
                c.setRewardCommands(key, cmds);
                Util.msg(s, "&aDodano komendę nagrody: &f" + text);
            }
            case "lista" -> {
                if (cmds.isEmpty()) Util.msg(s, "&8(brak komend)");
                for (int i = 0; i < cmds.size(); i++) Util.msg(s, "&7" + (i + 1) + ". &f" + cmds.get(i));
            }
            case "usun" -> {
                Integer n = a.length > 4 ? Util.parseInt(a[4]) : null;
                if (n == null || n < 1 || n > cmds.size()) { usage(s, "/bossadmin nagroda komenda usun <klucz> <numer>"); return; }
                String removed = cmds.remove(n - 1);
                c.setRewardCommands(key, cmds);
                Util.msg(s, "&aUsunięto: &f" + removed);
            }
            case "wyczysc" -> { c.setRewardCommands(key, new ArrayList<>()); Util.msg(s, "&aWyczyszczono komendy nagrody &f" + key); }
            default -> usage(s, "/bossadmin nagroda komenda <dodaj|lista|usun|wyczysc> <klucz> ...");
        }
    }

    private void help(CommandSender s) {
        String[] lines = {
                "&b&l=== Boss: Zimowy Grzmot - administracja ===",
                "&e/bossadmin panel &7- pełny panel GUI (statystyki, nagrody, arena)",
                "&e/bossadmin spawn [here] &7| &ekill &7| &eodlicz &7| &estatus",
                "&e/bossadmin ustaw <klucz> <wartość> &7- hp, damage, speed, scale, y-offset, yaw-offset, fazy, interwały...",
                "&e/bossadmin nazwa <nazwa> &7| &emodel <custom_model_data>",
                "&e/bossadmin arena ustaw [promień] &7| &earena promien <n> &7| &earena info &7| &etp",
                "&e/bossadmin czas <lista|dodaj|usun> [HH:mm] &7- godziny automatycznego spawnu",
                "&e/bossadmin nagroda gui <top1|top2|top3|udzial|ostatni>",
                "&e/bossadmin nagroda komenda <dodaj|lista|usun|wyczysc> <klucz> ...",
                "&e/bossadmin ochrona <perly|elytra|bloki> <true|false>",
                "&e/bossadmin reload &7| Gracze: &f/event &7(teleport na arenę)"
        };
        for (String l : lines) s.sendMessage(Util.raw(l));
    }

    private void usage(CommandSender s, String text) { Util.msg(s, "&cUżycie: &f" + text); }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("kalendarz.admin")) return List.of();
        List<String> out = new ArrayList<>();
        if (a.length == 1) out.addAll(SUB);
        else if (a.length == 2) {
            switch (a[0].toLowerCase()) {
                case "ustaw" -> out.addAll(NUM_KEYS);
                case "spawn" -> out.add("here");
                case "arena" -> out.addAll(List.of("ustaw", "promien", "info"));
                case "czas" -> out.addAll(List.of("lista", "dodaj", "usun"));
                case "nagroda" -> out.addAll(List.of("gui", "komenda"));
                case "ochrona" -> out.addAll(List.of("perly", "elytra", "bloki"));
                default -> { }
            }
        } else if (a.length == 3) {
            if (a[0].equalsIgnoreCase("nagroda") && a[1].equalsIgnoreCase("gui")) out.addAll(BossConfig.REWARD_KEYS);
            if (a[0].equalsIgnoreCase("nagroda") && a[1].equalsIgnoreCase("komenda")) out.addAll(List.of("dodaj", "lista", "usun", "wyczysc"));
            if (a[0].equalsIgnoreCase("ochrona")) out.addAll(List.of("true", "false"));
        } else if (a.length == 4 && a[0].equalsIgnoreCase("nagroda") && a[1].equalsIgnoreCase("komenda")) {
            out.addAll(BossConfig.REWARD_KEYS);
        }
        String last = a[a.length - 1].toLowerCase();
        out.removeIf(x -> !x.toLowerCase().startsWith(last));
        return out;
    }
}
