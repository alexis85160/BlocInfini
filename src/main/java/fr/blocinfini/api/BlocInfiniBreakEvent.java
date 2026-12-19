package fr.blocinfini.api;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Un joueur casse un Bloc Infini. Appelé avant que le plugin ne compte le bloc et ne donne les récompenses.
 * Annuler l'événement annule aussi la casse du bloc.
 */
public final class BlocInfiniBreakEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final UUID island;
    private final Block block;
    private final String phaseKey;
    private boolean cancelled;

    public BlocInfiniBreakEvent(Player player, UUID island, Block block, String phaseKey) {
        this.player = player; this.island = island; this.block = block; this.phaseKey = phaseKey;
    }

    public Player getPlayer() { return player; }
    /** Identifiant de l'île (UUID SuperiorSkyblock2, ou celui du chef en mode autonome). */
    public UUID getIsland() { return island; }
    public Block getBlock() { return block; }
    /** Clé de la phase en cours (nom de la section dans phases/*.yml). */
    public String getPhaseKey() { return phaseKey; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { this.cancelled = cancel; }
    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
