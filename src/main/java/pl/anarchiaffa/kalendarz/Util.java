package pl.anarchiaffa.kalendarz;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class Util {
    private static final LegacyComponentSerializer L = LegacyComponentSerializer.legacyAmpersand();

    private Util() {}

    /** Tekst z kodami & bez kursywy (do nazw/lore itemow). */
    public static Component c(String s) {
        return L.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> c(List<String> list) {
        List<Component> out = new ArrayList<>();
        for (String s : list) out.add(c(s));
        return out;
    }

    /** Tekst z kodami & (czat, tytuly). */
    public static Component raw(String s) {
        return L.deserialize(s);
    }

    public static void msg(CommandSender to, String text) {
        to.sendMessage(raw(KalendarzPlugin.get().prefix() + text));
    }

    public static String duration(long ms) {
        long s = Math.max(0, ms / 1000);
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m " + sec + "s";
        return sec + "s";
    }

    public static String itemName(ItemStack it) {
        ItemMeta m = it.getItemMeta();
        if (m != null && m.hasDisplayName() && m.displayName() != null) {
            return PlainTextComponentSerializer.plainText().serialize(m.displayName());
        }
        String n = it.getType().name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    public static ItemStack named(Material mat, String name, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(c(name));
        if (lore != null) meta.lore(c(lore));
        it.setItemMeta(meta);
        return it;
    }

    @SuppressWarnings("deprecation")
    public static ItemStack model(int cmd, String name, List<String> lore) {
        ItemStack it = named(Material.PAPER, name, lore);
        ItemMeta meta = it.getItemMeta();
        meta.setCustomModelData(cmd);
        it.setItemMeta(meta);
        return it;
    }

    public static Integer parseInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return null; }
    }

    public static Double parseDouble(String s) {
        try { return Double.parseDouble(s.replace(',', '.')); } catch (Exception e) { return null; }
    }
}
