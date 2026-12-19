package fr.blocinfini.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Une île va passer au prestige suivant. Appelé après les vérifications et avant le paiement :
 * annuler l'événement annule le prestige (rien n'est prélevé).
 */
public final class PrestigeEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final UUID island;
    private final int newPrestige;
    private final double cost;
    private boolean cancelled;

    public PrestigeEvent(Player player, UUID island, int newPrestige, double cost) {
        this.player = player; this.island = island; this.newPrestige = newPrestige; this.cost = cost;
    }

    public Player getPlayer() { return player; }
    public UUID getIsland() { return island; }
    public int getNewPrestige() { return newPrestige; }
    public double getCost() { return cost; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { this.cancelled = cancel; }
    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
