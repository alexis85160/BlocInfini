package fr.blocinfini.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Le gardien d'une phase a été vaincu : l'île passe à la phase suivante juste après. */
public final class GuardianDefeatEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID island;
    private final String phaseKey;
    private final Player killer;

    public GuardianDefeatEvent(UUID island, String phaseKey, @Nullable Player killer) {
        this.island = island; this.phaseKey = phaseKey; this.killer = killer;
    }

    public UUID getIsland() { return island; }
    public String getPhaseKey() { return phaseKey; }
    /** Le joueur qui a porté le dernier coup, ou null (mort par l'environnement). */
    public @Nullable Player getKiller() { return killer; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
