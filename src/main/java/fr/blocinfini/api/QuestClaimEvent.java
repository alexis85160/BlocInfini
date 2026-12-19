package fr.blocinfini.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** Événement pour les autres plugins : une quête a été réclamée. */
public final class QuestClaimEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player; private final UUID island; private final String quest;
    public QuestClaimEvent(Player p, UUID island, String quest) { this.player = p; this.island = island; this.quest = quest; }
    public Player getPlayer() { return player; }
    public UUID getIsland() { return island; }
    public String getQuest() { return quest; }
    @Override public @NotNull HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
