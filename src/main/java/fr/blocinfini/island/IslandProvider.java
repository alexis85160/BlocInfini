package fr.blocinfini.island;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/** Source des îles : SuperiorSkyblock2 ou le mode autonome du plugin. */
public interface IslandProvider {
    String name();

    /** Île du joueur (membre), ou null. */
    default UUID islandOf(Player p) { return islandOf(p.getUniqueId()); }

    /** Île d'un joueur connecté ou non (membre), ou null. */
    UUID islandOf(UUID player);

    /** Île qui contient cet endroit, ou null. */
    UUID islandAt(Location l);

    /** Emplacement par défaut du bloc magique pour une île. Peut créer l'île en mode autonome. */
    Location defaultBlockLocation(UUID island);

    /** Crée une île pour ce joueur si le mode le permet ; renvoie l'id ou null. */
    UUID createFor(Player p);

    boolean isLeader(Player p, UUID island);

    boolean isInside(UUID island, Location l);

    List<UUID> members(UUID island);

    UUID owner(UUID island);

    String islandName(UUID island);

    void teleport(Player p, UUID island, Location block);

    boolean exists(UUID island);
}
