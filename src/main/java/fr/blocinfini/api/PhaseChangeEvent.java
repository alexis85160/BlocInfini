package fr.blocinfini.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** Événement pour les autres plugins : une île change de phase (ou fait un prestige). */
public final class PhaseChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID island; private final int oldPhase, newPhase; private final boolean prestige;
    public PhaseChangeEvent(UUID island, int oldPhase, int newPhase, boolean prestige) {
        this.island = island; this.oldPhase = oldPhase; this.newPhase = newPhase; this.prestige = prestige;
    }
    public UUID getIsland() { return island; }
    public int getOldPhase() { return oldPhase; }
    public int getNewPhase() { return newPhase; }
    public boolean isPrestige() { return prestige; }
    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
