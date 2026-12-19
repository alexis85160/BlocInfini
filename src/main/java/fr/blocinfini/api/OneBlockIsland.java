package fr.blocinfini.api;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Vue en lecture seule de la progression d'une île (voir {@link BlocInfiniAPI}). */
public interface OneBlockIsland {
    /** Identifiant de l'île (UUID SuperiorSkyblock2, ou celui du chef en mode autonome). */
    UUID getId();

    String getName();

    @Nullable UUID getOwner();

    /** Position de la phase en cours (0 = première). */
    int getPhaseIndex();

    /** Clé de la phase en cours (nom de la section dans phases/*.yml). */
    String getPhaseKey();

    /** Nom affiché de la phase, avec ses codes couleur. */
    String getPhaseName();

    long getBlocksInPhase();

    long getBlocksRequired();

    long getTotalBlocks();

    int getPrestige();

    /** Toutes les phases sont terminées : le prestige est possible. */
    boolean isFinished();

    boolean isGuardianActive();

    /** Emplacement du Bloc Infini, ou null s'il n'est pas posé ou si son monde n'est pas chargé. */
    @Nullable Location getBlockLocation();

    /** Blocs cassés par ce joueur sur l'île. */
    long getContribution(UUID player);

    /** Niveau d'une amélioration (clé de ameliorations.yml), 0 si non achetée. */
    int getUpgradeLevel(String key);
}
