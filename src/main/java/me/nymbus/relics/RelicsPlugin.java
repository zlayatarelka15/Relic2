package me.nymbus.relics;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkEffectMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Основной класс. Публичные методы - это API для ивентов и других плагинов:
 * createItem, activeSphere, activeTalisman, sellMultiplier, setSuppressed.
 */
public final class RelicsPlugin extends JavaPlugin {

    private NamespacedKey relicKey, healthKey, knockbackKey;
    private final Set<UUID> suppressed = new HashSet<>();
    boolean enabled = true;     // /relic off выключает все эффекты на время ивента
    private int seconds;
    private final EffectTracker effects = new EffectTracker();
    private TalismanSlot talismanSlot;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        relicKey = new NamespacedKey(this, "relic");
        healthKey = new NamespacedKey(this, "health");
        knockbackKey = new NamespacedKey(this, "knockback");
        getServer().getPluginManager().registerEvents(new RelicListener(this), this);
        loadSettings();
        PluginCommand command = getCommand("relic");
        if (command != null) {
            RelicCommand executor = new RelicCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
        getServer().getScheduler().runTaskTimer(this, () -> {
            seconds++;
            for (Player p : getServer().getOnlinePlayers()) {
                update(p);
                if (seconds % 10 == 0 && !p.isDead()) feed(p);
            }
        }, 20L, 20L);
    }

    @Override
    public void onDisable() {
        getServer().getOnlinePlayers().forEach(this::clear);
    }

    static Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public ItemStack createItem(Relic relic) {
        ItemStack item = new ItemStack(relic.material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color("&f❄ " + relic.title + " &f❄"));
        List<Component> lore = new ArrayList<>();
        lore.add(color("&8&m                        "));
        // Полезные характеристики синим, вредные (с "!" в начале) красным.
        relic.lore.forEach(line -> lore.add(color(line.startsWith("!")
                ? " &c▸ " + line.substring(1) : " &9▸ " + line)));
        if (!relic.sphere) lore.add(color(" &9▸ Спасает от смерти как тотем"));
        lore.add(color("&8&m                        "));
        lore.add(color("&e" + (relic.sphere ? "Держите в левой руке" : talismanSlot.hint())));
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);
        meta.setCustomModelData(7001 + relic.ordinal());   // для будущего ресурспака
        meta.getPersistentDataContainer().set(relicKey, PersistentDataType.STRING, relic.id());
        if (meta instanceof FireworkEffectMeta star) {
            Color c = relic == Relic.HOLIDAY ? Color.LIME : Color.WHITE;
            star.setEffect(FireworkEffect.builder().withColor(c).build());
        }
        if (meta instanceof SkullMeta skull && relic.texture() != null) {
            UUID id = UUID.nameUUIDFromBytes(relic.id().getBytes(StandardCharsets.UTF_8));
            PlayerProfile profile = getServer().createPlayerProfile(id, "nymbus_orb");
            PlayerTextures textures = profile.getTextures();
            try {
                textures.setSkin(URI.create(relic.texture()).toURL());
            } catch (MalformedURLException e) {
                getLogger().warning("Неверная текстура: " + relic.id());
            }
            profile.setTextures(textures);
            skull.setOwnerProfile(profile);
        }
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        item.setItemMeta(meta);
        return item;
    }

    public Relic relicOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(relicKey, PersistentDataType.STRING);
        return id == null ? null : Relic.byId(id);
    }

    boolean active(Player p) {
        if (!enabled || suppressed.contains(p.getUniqueId())) return false;
        String world = p.getWorld().getName();
        return getConfig().getStringList("disabled-worlds").stream().noneMatch(world::equalsIgnoreCase);
    }

    TalismanSlot talismanSlot() {
        return talismanSlot;
    }

    /** Перечитывает настройки и сразу пересчитывает эффекты. */
    void loadSettings() {
        String raw = getConfig().getString("talisman-slot", "anyhand");
        talismanSlot = TalismanSlot.parse(raw);
        if (talismanSlot == null) {
            getLogger().warning("talisman-slot: \"" + raw + "\" не распознан, использую anyhand.");
            talismanSlot = TalismanSlot.parse("anyhand");
        }
        getServer().getOnlinePlayers().forEach(this::update);
    }

    public Relic activeSphere(Player p) {
        if (!active(p)) return null;
        Relic r = relicOf(p.getInventory().getItemInOffHand());
        return r != null && r.sphere ? r : null;
    }

    public Relic activeTalisman(Player p) {
        if (!active(p)) return null;
        int slot = talismanSlot.find(p.getInventory(), this);
        return slot < 0 ? null : relicOf(p.getInventory().getItem(slot));
    }

    /** Для плагина скупки: цену продажи нужно умножить на это число. */
    public double sellMultiplier(Player p) {
        return activeTalisman(p) == Relic.GIFT ? 1.10 : 1.0;
    }

    /** Ивент может временно выключить эффекты конкретному игроку. */
    public void setSuppressed(Player p, boolean value) {
        if (value) suppressed.add(p.getUniqueId());
        else suppressed.remove(p.getUniqueId());
        update(p);
    }

    boolean proc(Player p, Relic relic) {
        RelicProcEvent event = new RelicProcEvent(p, relic);
        getServer().getPluginManager().callEvent(event);
        return !event.isCancelled();
    }

    /** Пересчёт на следующем тике: в момент события инвентарь ещё старый. */
    void updateLater(Player p) {
        getServer().getScheduler().runTask(this, () -> {
            if (p.isOnline()) update(p);
        });
    }

    void update(Player p) {
        if (p.isDead()) return;
        Relic sphere = activeSphere(p);
        Relic talisman = activeTalisman(p);
        long time = getServer().getWorlds().get(0).getTime();   // ночь одна для всех измерений
        if (talisman == Relic.MIDNIGHT && (time < 13000 || time >= 23000)) talisman = null;

        double health = (sphere == null ? 0 : sphere.health) + (talisman == null ? 0 : talisman.health);
        setModifier(p, Attribute.GENERIC_MAX_HEALTH, healthKey, health);
        setModifier(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, knockbackKey, sphere == Relic.CRYSTAL ? 0.3 : 0);

        // Сначала собираем все эффекты: у двух реликвий берётся больший уровень.
        Map<PotionEffectType, Integer> wanted = new HashMap<>();
        if (sphere != null) {
            switch (sphere) {
                case CRYSTAL -> wanted.merge(PotionEffectType.RESISTANCE, 0, Math::max);
                case HOLIDAY -> wanted.merge(PotionEffectType.HASTE, 0, Math::max);
                case FIRES -> wanted.merge(PotionEffectType.STRENGTH, 0, Math::max);
                case BLIZZARD -> wanted.merge(PotionEffectType.SPEED, 1, Math::max);
                default -> { }
            }
        }
        if (talisman == Relic.FIR) {
            wanted.merge(PotionEffectType.REGENERATION, 0, Math::max);
        } else if (talisman == Relic.MIDNIGHT) {
            wanted.merge(PotionEffectType.STRENGTH, 0, Math::max);
            wanted.merge(PotionEffectType.SPEED, 0, Math::max);
        }
        effects.apply(p, wanted);
    }

    /** Насыщение талисмана Ёлки: +1 голода раз в 10 секунд. */
    private void feed(Player p) {
        if (activeTalisman(p) == Relic.FIR && p.getFoodLevel() < 20) p.setFoodLevel(p.getFoodLevel() + 1);
    }

    private void setModifier(Player p, Attribute attribute, NamespacedKey key, double value) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance == null) return;
        for (AttributeModifier m : new ArrayList<>(instance.getModifiers())) {
            if (m.getKey().equals(key)) {
                if (m.getAmount() == value) return;
                instance.removeModifier(m);
            }
        }
        if (value != 0) {
            instance.addModifier(new AttributeModifier(key, value,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
        AttributeInstance max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (max != null && p.getHealth() > max.getValue()) p.setHealth(max.getValue());
    }

    void clear(Player p) {
        effects.apply(p, Map.of());
        clearAttributes(p);
    }

    void forgetEffects(Player p) {
        effects.forget(p);
    }

    private void clearAttributes(Player p) {
        setModifier(p, Attribute.GENERIC_MAX_HEALTH, healthKey, 0);
        setModifier(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, knockbackKey, 0);
    }
}
