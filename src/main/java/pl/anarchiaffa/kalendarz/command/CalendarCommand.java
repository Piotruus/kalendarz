package pl.anarchiaffa.kalendarz.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import pl.anarchiaffa.kalendarz.CalType;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

/** /kalendarz [normal|premium|skrzynka] */
public final class CalendarCommand implements CommandExecutor {
    private final KalendarzPlugin plugin;

    public CalendarCommand(KalendarzPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Tylko dla graczy.");
            return true;
        }
        if (args.length > 0) {
            String a = args[0].toLowerCase();
            if (a.startsWith("s")) { plugin.calendarGui().openMail(p); return true; }
            CalType t = CalType.parse(a);
            if (t != null) { plugin.calendarGui().open(p, t); return true; }
            Util.msg(p, "&cUżycie: &f/kalendarz [normal|premium|skrzynka]");
            return true;
        }
        plugin.calendarGui().open(p, CalType.NORMAL);
        return true;
    }
}
