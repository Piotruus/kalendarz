package pl.anarchiaffa.kalendarz;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** Bon "Zlota Gwiazda Adwentu" aktywujacy karnet Premium. */
public final class VoucherManager implements Listener {
    private final KalendarzPlugin plugin;
    private final NamespacedKey key;

    public VoucherManager(KalendarzPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "voucher");
    }

    @SuppressWarnings("deprecation")
    public ItemStack create(int amount) {
        ItemStack it = new ItemStack(Material.PAPER, Math.max(1, amount));
        ItemMeta m = it.getItemMeta();
        m.displayName(Util.c(plugin.getConfig().getString("voucher.name", "&6&lZłota Gwiazda Adwentu")));
        m.lore(Util.c(plugin.getConfig().getStringList("voucher.lore")));
        m.setCustomModelData(plugin.getConfig().getInt("voucher.custom-model-data", 1001));
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public boolean isVoucher(ItemStack it) {
        if (it == null || it.getType() != Material.PAPER || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (!isVoucher(it)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (plugin.service().hasAccess(p, CalType.PREMIUM)) {
            Util.msg(p, "&cMasz już aktywny karnet Premium.");
            return;
        }
        it.setAmount(it.getAmount() - 1);
        plugin.data().setVoucherPremium(p.getUniqueId(), true);
        plugin.data().save();
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        p.spawnParticle(Particle.FIREWORK, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.05);
        Util.msg(p, "&dKarnet Premium aktywowany! &7Otwórz &f/kalendarz premium&7.");
    }
}
