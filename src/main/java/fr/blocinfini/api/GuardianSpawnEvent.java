package fr.blocinfini.api;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** Le gardien d'une phase vient d'apparaître (fin de phase, ou réapparition après un redémarrage). */
public final class GuardianSpawnEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID island;
    private final String phaseKey;
    private final LivingEntity guardian;

    public GuardianSpawnEvent(UUID island, String phaseKey, LivingEntity guardian) {
        this.island = island; this.phaseKey = phaseKey; this.guardian = guardian;
    }

    public UUID getIsland() { return island; }
    public String getPhaseKey() { return phaseKey; }
    public LivingEntity getGuardian() { return guardian; }

    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
