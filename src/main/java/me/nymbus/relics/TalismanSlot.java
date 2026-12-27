package me.nymbus.relics;

import org.bukkit.inventory.PlayerInventory;

import java.util.Locale;

/** Где работает талисман: offhand, mainhand, anyhand или слот хотбара 0..8. */
record TalismanSlot(Mode mode, int slot) {

    enum Mode { OFFHAND, MAINHAND, ANYHAND, HOTBAR }

    /** Возвращает null, если значение непонятно. Исключений не бросает. */
    static TalismanSlot parse(String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "offhand" -> new TalismanSlot(Mode.OFFHAND, -1);
            case "mainhand" -> new TalismanSlot(Mode.MAINHAND, -1);
            case "anyhand" -> new TalismanSlot(Mode.ANYHAND, -1);
            default -> value.matches("[0-8]")
                    ? new TalismanSlot(Mode.HOTBAR, value.charAt(0) - '0') : null;
        };
    }

    /** Номер слота инвентаря с действующим талисманом или -1. 40 - левая рука. */
    int find(PlayerInventory inventory, RelicsPlugin plugin) {
        int main = inventory.getHeldItemSlot();
        return switch (mode) {
            case OFFHAND -> check(inventory, 40, plugin);
            case MAINHAND -> check(inventory, main, plugin);
            case ANYHAND -> check(inventory, main, plugin) >= 0 ? main : check(inventory, 40, plugin);
            case HOTBAR -> check(inventory, slot, plugin);
        };
    }

    private static int check(PlayerInventory inventory, int slot, RelicsPlugin plugin) {
        Relic relic = plugin.relicOf(inventory.getItem(slot));
        return relic != null && !relic.sphere ? slot : -1;
    }

    String hint() {
        return switch (mode) {
            case OFFHAND -> "Держите в левой руке";
            case MAINHAND -> "Держите в правой руке";
            case ANYHAND -> "Держите в любой руке";
            case HOTBAR -> "Держите в " + (slot + 1) + " слоте хотбара";
        };
    }
}
