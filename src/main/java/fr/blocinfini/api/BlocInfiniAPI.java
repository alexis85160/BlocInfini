package fr.blocinfini.api;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.game.Boosters;
import fr.blocinfini.model.Phase;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Point d'entrée pour les autres plugins.
 * <pre>{@code
 * BlocInfiniAPI.getIslandOf(player).ifPresent(ile ->
 *     player.sendMessage("Phase " + (ile.getPhaseIndex() + 1) + " : " + ile.getTotalBlocks() + " blocs"));
 * }</pre>
 * Les événements sont dans ce même paquet : {@link BlocInfiniBreakEvent}, {@link PhaseChangeEvent},
 * {@link GuardianSpawnEvent}, {@link GuardianDefeatEvent}, {@link PrestigeEvent}, {@link QuestClaimEvent}.
 */
public final class BlocInfiniAPI {
    private BlocInfiniAPI() {}

    private static BlocInfini plugin() {
        BlocInfini p = BlocInfini.get();
        if (p == null || !p.isEnabled()) throw new IllegalStateException("Bloc Infini n'est pas activé");
        return p;
    }

    /** Bloc Infini est-il chargé et activé ? */
    public static boolean isReady() {
        BlocInfini p = BlocInfini.get();
        return p != null && p.isEnabled();
    }

    public static Optional<OneBlockIsland> getIsland(UUID islandId) {
        IslandData d = plugin().store().get(islandId);
        return Optional.ofNullable(d == null ? null : new View(d));
    }

    /** Île du joueur, si elle a déjà un Bloc Infini. Ne crée rien. */
    public static Optional<OneBlockIsland> getIslandOf(Player player) {
        IslandData d = plugin().engine().find(player);
        return Optional.ofNullable(d == null ? null : new View(d));
    }

    /** Île dont le Bloc Infini se trouve exactement à cet endroit. */
    public static Optional<OneBlockIsland> getIslandAt(Location blockLocation) {
        IslandData d = plugin().store().atBlock(blockLocation);
        return Optional.ofNullable(d == null ? null : new View(d));
    }

    /** Ce bloc est-il un Bloc Infini ? */
    public static boolean isMagicBlock(Block block) {
        return block != null && plugin().store().atBlock(block.getLocation()) != null;
    }

    /** Les n meilleures îles (prestige, puis blocs cassés). */
    public static List<OneBlockIsland> getTop(int n) {
        List<OneBlockIsland> out = new ArrayList<>();
        for (IslandData d : plugin().store().top(n)) out.add(new View(d));
        return out;
    }

    /** Multiplicateur du booster en cours (ARGENT, COFFRE, XP, BUTIN, BLOCS), 1 si aucun. */
    public static double getBoosterMultiplier(String type) {
        try { return plugin().boosters().mult(Boosters.Type.valueOf(type.toUpperCase(Locale.ROOT))); }
        catch (IllegalArgumentException e) { return 1.0; }
    }

    private record View(IslandData d) implements OneBlockIsland {
        private Phase phase() { return BlocInfini.get().engine().phase(d); }
        @Override public UUID getId() { return d.id; }
        @Override public String getName() { return d.name; }
        @Override public @Nullable UUID getOwner() { return d.owner; }
        @Override public int getPhaseIndex() { return d.phase; }
        @Override public String getPhaseKey() { return phase().key; }
        @Override public String getPhaseName() { return phase().name; }
        @Override public long getBlocksInPhase() { return d.blocksInPhase; }
        @Override public long getBlocksRequired() { return phase().required; }
        @Override public long getTotalBlocks() { return d.totalBlocks; }
        @Override public int getPrestige() { return d.prestige; }
        @Override public boolean isFinished() { return d.finished; }
        @Override public boolean isGuardianActive() { return d.guardianActive; }
        @Override public @Nullable Location getBlockLocation() { return d.blockLocation(); }
        @Override public long getContribution(UUID player) { return d.contribution(player); }
        @Override public int getUpgradeLevel(String key) { return d.upgrade(key); }
    }
}
