package pl.anarchiaffa.kalendarz;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Logika kalendarza: dostep, cooldown, odbior nagrod. */
public final class CalendarService {
    public enum State { COLLECTED, READY, NEXT, LOCKED }
    public enum Result { OK, NO_ACCESS, DONE, COOLDOWN }

    private final KalendarzPlugin plugin;

    public CalendarService(KalendarzPlugin plugin) { this.plugin = plugin; }

    public int totalDays() { return Math.max(1, Math.min(24, plugin.getConfig().getInt("total-days", 24))); }

    public long cooldownMs() {
        return (long) (plugin.getConfig().getDouble("cooldown-hours", 24.0) * 3_600_000L);
    }

    public boolean hasAccess(Player p, CalType t) {
        if (t == CalType.NORMAL) return p.hasPermission("kalendarz.use");
        return p.hasPermission(plugin.getConfig().getString("premium-permission", "kalendarz.premium"))
                || plugin.data().hasVoucherPremium(p.getUniqueId());
    }

    /** Ile ms zostalo do kolejnego odbioru (0 = mozna odebrac). */
    public long remaining(UUID id, CalType t) {
        int claimed = plugin.data().getDay(id, t);
        if (claimed <= 0) return 0;
        long end = plugin.data().getLast(id, t) + cooldownMs();
        return Math.max(0, end - System.currentTimeMillis());
    }

    public State state(UUID id, CalType t, int day) {
        int claimed = plugin.data().getDay(id, t);
        if (day <= claimed) return State.COLLECTED;
        if (day == claimed + 1) return remaining(id, t) <= 0 ? State.READY : State.NEXT;
        return State.LOCKED;
    }

    public Result claim(Player p, CalType t, boolean force) {
        if (!force && !hasAccess(p, t)) return Result.NO_ACCESS;
        UUID id = p.getUniqueId();
        int claimed = plugin.data().getDay(id, t);
        if (claimed >= totalDays()) return Result.DONE;
        if (!force && remaining(id, t) > 0) return Result.COOLDOWN;
        int day = claimed + 1;
        plugin.data().setDay(id, t, day);
        plugin.data().setLast(id, t, System.currentTimeMillis());
        plugin.data().save();
        give(p, plugin.rewards().items(t, day), plugin.rewards().commands(t, day));
        return Result.OK;
    }

    /** Daje itemy (nadmiar trafia do skrzynki odbioru) i wykonuje komendy z {player}. */
    public void give(Player p, List<ItemStack> items, List<String> commands) {
        List<ItemStack> overflow = new ArrayList<>();
        for (ItemStack it : items) {
            overflow.addAll(p.getInventory().addItem(it.clone()).values());
        }
        if (!overflow.isEmpty()) {
            plugin.data().addMailbox(p.getUniqueId(), overflow);
            plugin.data().save();
            Util.msg(p, "&eEkwipunek pełny! Reszta nagrody czeka w &6/kalendarz skrzynka&e.");
        }
        for (String cmd : commands) {
            String run = cmd.startsWith("/") ? cmd.substring(1) : cmd;
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), run.replace("{player}", p.getName()));
        }
    }
}
