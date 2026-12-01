package pl.anarchiaffa.kalendarz;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import pl.anarchiaffa.kalendarz.boss.BossManager;
import pl.anarchiaffa.kalendarz.boss.BossPanel;
import pl.anarchiaffa.kalendarz.boss.BossRewardGui;
import pl.anarchiaffa.kalendarz.command.BossAdminCommand;
import pl.anarchiaffa.kalendarz.command.CalendarCommand;
import pl.anarchiaffa.kalendarz.command.EventCommand;
import pl.anarchiaffa.kalendarz.command.KalendarzAdminCommand;
import pl.anarchiaffa.kalendarz.gui.CalendarGui;
import pl.anarchiaffa.kalendarz.gui.EditorGui;

public final class KalendarzPlugin extends JavaPlugin {
    private static KalendarzPlugin instance;

    private DataStore data;
    private RewardStore rewards;
    private CalendarService service;
    private VoucherManager voucher;
    private CalendarGui calendarGui;
    private EditorGui editor;
    private BossManager boss;
    private BossPanel bossPanel;
    private BossRewardGui bossRewardGui;

    public static KalendarzPlugin get() { return instance; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        data = new DataStore(this);
        rewards = new RewardStore(this);
        service = new CalendarService(this);
        voucher = new VoucherManager(this);
        calendarGui = new CalendarGui(this);
        editor = new EditorGui(this);
        boss = new BossManager(this);
        bossPanel = new BossPanel(this);
        bossRewardGui = new BossRewardGui(this);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(voucher, this);
        pm.registerEvents(calendarGui, this);
        pm.registerEvents(editor, this);
        pm.registerEvents(bossPanel, this);
        pm.registerEvents(bossRewardGui, this);

        reg("kalendarz", new CalendarCommand(this), null);
        KalendarzAdminCommand admin = new KalendarzAdminCommand(this);
        reg("kalendarzadmin", admin, admin);
        BossAdminCommand bossCmd = new BossAdminCommand(this);
        reg("bossadmin", bossCmd, bossCmd);
        reg("event", new EventCommand(this), null);

        getLogger().info("KalendarzAdwentowy wlaczony.");
    }

    @Override
    public void onDisable() {
        if (boss != null) boss.shutdown();
        if (data != null) data.save();
        if (rewards != null) rewards.save();
    }

    private void reg(String name, org.bukkit.command.CommandExecutor ex, org.bukkit.command.TabCompleter tc) {
        PluginCommand c = getCommand(name);
        if (c == null) {
            getLogger().severe("Brak komendy w plugin.yml: " + name);
            return;
        }
        c.setExecutor(ex);
        if (tc != null) c.setTabCompleter(tc);
    }

    public void reloadAll() {
        reloadConfig();
        data.reload();
        rewards.reload();
        boss.reloadConfig();
    }

    public String prefix() { return getConfig().getString("prefix", "&6[Adwent] &7"); }

    public DataStore data() { return data; }
    public RewardStore rewards() { return rewards; }
    public CalendarService service() { return service; }
    public VoucherManager voucher() { return voucher; }
    public CalendarGui calendarGui() { return calendarGui; }
    public EditorGui editor() { return editor; }
    public BossManager boss() { return boss; }
    public BossPanel bossPanel() { return bossPanel; }
    public BossRewardGui bossRewardGui() { return bossRewardGui; }
}
