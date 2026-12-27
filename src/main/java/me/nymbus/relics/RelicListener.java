package me.nymbus.relics;

import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class RelicListener implements Listener {

    // Только обычный дроп: иначе можно дюпнуть вещи, которые подобрал моб.
    private static final Set<Material> MOB_DROPS = Set.of(Material.ROTTEN_FLESH, Material.BONE,
            Material.STRING, Material.SPIDER_EYE, Material.GUNPOWDER, Material.SLIME_BALL,
            Material.LEATHER, Material.ENDER_PEARL, Material.BLAZE_ROD, Material.GHAST_TEAR,
            Material.FEATHER, Material.BEEF, Material.PORKCHOP, Material.CHICKEN, Material.MUTTON);

    private final RelicsPlugin plugin;
    private final Map<UUID, Long> fireCooldown = new HashMap<>();
    private final Map<UUID, Long> slowCooldown = new HashMap<>();

    RelicListener(RelicsPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean ready(Map<UUID, Long> map, UUID id, int seconds) {
        long now = System.currentTimeMillis();
        if (map.getOrDefault(id, 0L) > now) return false;
        map.put(id, now + seconds * 1000L);
        return true;
    }

    private boolean chance(double percent) {
        return ThreadLocalRandom.current().nextDouble(100) < percent;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;

        if (e.getDamager() instanceof Player attacker && e.getEntity() instanceof LivingEntity target
                && plugin.activeSphere(attacker) == Relic.FIRES
                && attacker.getAttackCooldown() >= 0.9f
                && chance(plugin.getConfig().getDouble("fire.chance", 20))
                && ready(fireCooldown, attacker.getUniqueId(), plugin.getConfig().getInt("fire.cooldown", 6))
                && plugin.proc(attacker, Relic.FIRES)) {
            target.setFireTicks(Math.max(target.getFireTicks(), 60));
            e.setDamage(e.getDamage() + 2);
        }

        if (e.getEntity() instanceof Player victim && plugin.activeTalisman(victim) == Relic.SNOWFLAKE
                && e.getDamager() instanceof LivingEntity attacker) {
            if (attacker.getFallDistance() > 0 && !attacker.isOnGround() && !attacker.isInWater()) {
                e.setDamage(e.getDamage() * 0.9);
            }
            if (ready(slowCooldown, victim.getUniqueId(), plugin.getConfig().getInt("slow-cooldown", 9))
                    && plugin.proc(victim, Relic.SNOWFLAKE)) {
                attacker.addPotionEffect(new org.bukkit.potion.PotionEffect(
                        org.bukkit.potion.PotionEffectType.SLOWNESS, 60, 0));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (plugin.activeSphere(e.getPlayer()) == Relic.HOLIDAY) {
            e.setExpToDrop((int) Math.ceil(e.getExpToDrop() * 1.25));
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        LivingEntity mob = e.getEntity();
        Player killer = mob.getKiller();
        if (killer == null || mob instanceof Player) return;
        if (plugin.activeSphere(killer) == Relic.HOLIDAY) {
            e.setDroppedExp((int) Math.ceil(e.getDroppedExp() * 1.25));
        }
        if (plugin.activeTalisman(killer) == Relic.GIFT
                && chance(plugin.getConfig().getDouble("bonus-drop-chance", 15))
                && plugin.proc(killer, Relic.GIFT)) {
            List<ItemStack> extra = new ArrayList<>();
            for (ItemStack drop : e.getDrops()) {
                if (MOB_DROPS.contains(drop.getType()) && !drop.hasItemMeta()) extra.add(drop.clone());
            }
            e.getDrops().addAll(extra);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOreDrop(BlockDropItemEvent e) {
        Material block = e.getBlockState().getType();
        boolean ore = block.name().endsWith("_ORE") || block == Material.ANCIENT_DEBRIS;
        Player p = e.getPlayer();
        if (!ore || plugin.activeTalisman(p) != Relic.GIFT
                || !chance(plugin.getConfig().getDouble("bonus-drop-chance", 15))
                || !plugin.proc(p, Relic.GIFT)) {
            return;
        }
        for (Item item : e.getItems()) {
            ItemStack stack = item.getItemStack();
            // Сама руда (шёлковое касание, обломки) не удваивается, иначе бесконечный дюп.
            if (stack.getType() != block) {
                e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation(), stack.clone());
            }
        }
    }

    /** Реликвии нельзя ставить и использовать как обычные предметы. */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        if (plugin.relicOf(e.getItem()) != null) e.setUseItemInHand(Event.Result.DENY);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.relicOf(e.getItemInHand()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack item : e.getInventory().getMatrix()) {
            if (plugin.relicOf(item) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    /** При смерти сферы и талисманы исчезают: не выпадают и не остаются. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent e) {
        plugin.clear(e.getEntity());
        plugin.forgetEffects(e.getEntity());
        e.getDrops().removeIf(item -> plugin.relicOf(item) != null);
        e.getItemsToKeep().removeIf(item -> plugin.relicOf(item) != null);
        if (e.getKeepInventory()) {
            var inventory = e.getEntity().getInventory();
            for (int slot = 0; slot < inventory.getSize(); slot++) {
                if (plugin.relicOf(inventory.getItem(slot)) != null) inventory.setItem(slot, null);
            }
        }
    }

    /** Тотем в руке срабатывает сам; из слота хотбара спасаем здесь. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onResurrect(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        EquipmentSlot hand = e.getHand();
        if (hand != null) {
            if (plugin.relicOf(p.getInventory().getItem(hand)) != null && !plugin.active(p)) {
                e.setCancelled(true);     // в запрещённом мире реликвия не спасает
            }
        } else if (e.isCancelled() && plugin.activeTalisman(p) != null) {
            int slot = plugin.talismanSlot().find(p.getInventory(), plugin);
            e.setCancelled(false);
            p.getInventory().setItem(slot, null);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterResurrect(EntityResurrectEvent e) {
        if (e.getEntity() instanceof Player p) {
            plugin.forgetEffects(p);     // тотем снимает все эффекты
            plugin.updateLater(p);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.updateLater(e.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        plugin.updateLater(e.getPlayer());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        plugin.update(e.getPlayer());
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent e) {
        plugin.updateLater(e.getPlayer());
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        plugin.updateLater(e.getPlayer());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        plugin.updateLater(e.getPlayer());
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p) plugin.updateLater(p);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p) plugin.updateLater(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.clear(e.getPlayer());
        plugin.forgetEffects(e.getPlayer());
    }
}
