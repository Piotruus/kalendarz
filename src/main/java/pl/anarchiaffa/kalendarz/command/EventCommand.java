package pl.anarchiaffa.kalendarz.command;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import pl.anarchiaffa.kalendarz.KalendarzPlugin;
import pl.anarchiaffa.kalendarz.Util;

/** /event - teleport na arene bossa. */
public final class EventCommand implements CommandExecutor {
    private final KalendarzPlugin plugin;

    public EventCommand(KalendarzPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Tylko dla graczy.");
            return true;
        }
        Location arena = plugin.boss().config().arena();
        if (arena == null) {
            Util.msg(p, "&cArena eventowa nie jest jeszcze ustawiona.");
            return true;
        }
        p.teleport(arena);
        Util.msg(p, "&bTeleportowano na arenę eventową!");
        return true;
    }
}
