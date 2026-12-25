package me.narengiy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class SimpleSettings extends JavaPlugin implements Listener {

    // slots are counted from 0
    private static final int MOB_SLOT = 11;
    private static final int PAY_SLOT = 12;
    private static final double MOB_RADIUS = 128;

    private NamespacedKey mobKey;

    private static final class Menu implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    @Override
    public void onEnable() {
        mobKey = new NamespacedKey(this, "no_mob_spawn");
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        Menu menu = new Menu();
        menu.inventory = Bukkit.createInventory(menu, 45, Component.text("ꜱᴇᴛᴛɪɴɢꜱ"));
        fill(menu.inventory, player);
        player.openInventory(menu.inventory);
        return true;
    }

    private void fill(Inventory inv, Player player) {
        inv.setItem(MOB_SLOT, button(Material.ENDER_EYE, "ᴅɪꜱᴀʙʟᴇ ᴍᴏʙ ꜱᴘᴀᴡɴ", mobsDisabled(player)));
        Boolean pay = acceptsPay(player);
        if (pay != null) inv.setItem(PAY_SLOT, button(Material.EMERALD, "ᴀʟʟᴏᴡ ᴘᴀʏᴍᴇɴᴛꜱ", pay));
    }

    private ItemStack button(Material material, String name, boolean on) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(text(name, NamedTextColor.WHITE));
        meta.lore(List.of(Component.empty(),
                on ? text("ᴏɴ", NamedTextColor.GREEN) : text("ᴏꜰꜰ", NamedTextColor.RED)));
        item.setItemMeta(meta);
        return item;
    }

    private Component text(String value, NamedTextColor color) {
        return Component.text(value, color).decoration(TextDecoration.ITALIC, false);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true); // nothing can be taken or put in
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!e.isLeftClick() && !e.isRightClick()) return;

        if (e.getSlot() == MOB_SLOT) {
            player.getPersistentDataContainer().set(mobKey, PersistentDataType.BOOLEAN, !mobsDisabled(player));
        } else if (e.getSlot() == PAY_SLOT) {
            Boolean pay = acceptsPay(player);
            if (pay == null) return;
            setAcceptsPay(player, !pay);
        } else {
            return;
        }
        fill(e.getView().getTopInventory(), player);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1f);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ---------- mob spawning ----------

    private boolean mobsDisabled(Player p) {
        return p.getPersistentDataContainer().getOrDefault(mobKey, PersistentDataType.BOOLEAN, false);
    }

    // blocks natural hostile spawns when the closest player has the option on
    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        SpawnReason reason = e.getSpawnReason();
        if (reason != SpawnReason.NATURAL && reason != SpawnReason.PATROL
                && reason != SpawnReason.REINFORCEMENTS) return;
        if (!(e.getEntity() instanceof Enemy)) return;

        Location at = e.getLocation();
        Player closest = null;
        double best = MOB_RADIUS * MOB_RADIUS;
        for (Player p : at.getWorld().getPlayers()) {
            double distance = p.getLocation().distanceSquared(at);
            if (distance < best) {
                best = distance;
                closest = p;
            }
        }
        if (closest != null && mobsDisabled(closest)) e.setCancelled(true);
    }

    // ---------- payments (uses Essentials, same setting as /paytoggle) ----------

    private Object essentialsUser(Player p) throws ReflectiveOperationException {
        Plugin ess = getServer().getPluginManager().getPlugin("Essentials");
        if (ess == null || !ess.isEnabled()) return null;
        return ess.getClass().getMethod("getUser", Player.class).invoke(ess, p);
    }

    private Boolean acceptsPay(Player p) {
        try {
            Object user = essentialsUser(p);
            if (user == null) return null;
            return (Boolean) user.getClass().getMethod("isAcceptingPay").invoke(user);
        } catch (ReflectiveOperationException e) {
            getLogger().severe("Could not read Essentials pay setting: " + e);
            return null;
        }
    }

    private void setAcceptsPay(Player p, boolean value) {
        try {
            Object user = essentialsUser(p);
            if (user != null) user.getClass().getMethod("setAcceptingPay", boolean.class).invoke(user, value);
        } catch (ReflectiveOperationException e) {
            getLogger().severe("Could not change Essentials pay setting: " + e);
        }
    }
}
