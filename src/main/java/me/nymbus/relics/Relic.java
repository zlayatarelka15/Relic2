package me.nymbus.relics;

import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

/** Все сферы и талисманы: вид, описание и бонус здоровья. */
public enum Relic {
    CRYSTAL(true, Material.PLAYER_HEAD, "&b&lСФЕРА ХРУСТАЛЯ", 2,
            "Сопротивление I", "Стойкость к откидыванию", "+2 HP"),
    HOLIDAY(true, Material.PLAYER_HEAD, "&a&lСФЕРА ПРАЗДНИКА", 2,
            "+25% опыта с мобов и руды", "Спешка I", "+2 HP"),
    FIRES(true, Material.PLAYER_HEAD, "&6&lСФЕРА ОГНЕЙ", 0,
            "Сила I", "Шанс поджечь цель на 3 сек.", "-2 HP цели при поджоге"),
    BLIZZARD(true, Material.PLAYER_HEAD, "&f&lСФЕРА ВЬЮГИ", 4,
            "Скорость II", "+4 HP"),
    SNOWFLAKE(false, Material.TOTEM_OF_UNDYING, "&3&lТАЛИСМАН СНЕЖИНКИ", 2,
            "-10% входящего крит-урона", "Замедляет атакующего", "+2 HP"),
    FIR(false, Material.TOTEM_OF_UNDYING, "&2&lТАЛИСМАН ЁЛКИ", 4,
            "Регенерация I", "Насыщение", "+4 HP"),
    GIFT(false, Material.TOTEM_OF_UNDYING, "&c&lТАЛИСМАН ПОДАРКА", -2,
            "Шанс на дополнительный дроп", "+10% к скупке", "!-2 HP"),
    MIDNIGHT(false, Material.TOTEM_OF_UNDYING, "&5&lТАЛИСМАН ПОЛНОЧИ", 6,
            "Только ночью:", "Сила I", "Скорость I", "+6 HP");

    /** Текстура головы для сфер, у талисманов null. */
    String texture() {
        String hash = switch (this) {
            case CRYSTAL -> "e6799bfaa3a2c63ad85dd378e66d57d9a97a3f86d0d9f683c498632f4f5c";
            case HOLIDAY -> "96c8447a8b6b0e0c7e7629c6898ec9c749a7a0a2b452b9c3852c7847bb4dc5";
            case FIRES -> "c3687e25c632bce8aa61e0d64c24e694c3eea629ea944f4cf30dcfb4fbce071";
            case BLIZZARD -> "f8220282f2ee599511b4fc746111c9736d7b491e8bcfb648a8a15629281ee5";
            default -> null;
        };
        return hash == null ? null : "http://textures.minecraft.net/texture/" + hash;
    }

    final boolean sphere;
    final Material material;
    final String title;
    final int health;
    final List<String> lore;

    Relic(boolean sphere, Material material, String title, int health, String... lore) {
        this.sphere = sphere;
        this.material = material;
        this.title = title;
        this.health = health;
        this.lore = List.of(lore);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean isSphere() {
        return sphere;
    }

    public static Relic byId(String id) {
        for (Relic r : values()) {
            if (r.id().equalsIgnoreCase(id)) return r;
        }
        return null;
    }
}
