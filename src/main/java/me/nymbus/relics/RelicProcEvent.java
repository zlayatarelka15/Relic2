package me.nymbus.relics;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Вызывается перед срабатыванием шанса (поджог, замедление, доп. дроп). Ивент может отменить. */
public final class RelicProcEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Relic relic;
    private boolean cancelled;

    public RelicProcEvent(Player player, Relic relic) {
        super(player);
        this.relic = relic;
    }

    public Relic getRelic() {
        return relic;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
