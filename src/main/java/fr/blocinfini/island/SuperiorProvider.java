package fr.blocinfini.island;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import fr.blocinfini.BlocInfini;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SuperiorProvider implements IslandProvider {
    private final BlocInfini plugin;

    public SuperiorProvider(BlocInfini plugin) { this.plugin = plugin; }

    @Override public String name() { return "SuperiorSkyblock2"; }

    private Island island(UUID id) { return id == null ? null : SuperiorSkyblockAPI.getIslandByUUID(id); }

    @Override public UUID islandOf(Player p) {
        SuperiorPlayer sp = SuperiorSkyblockAPI.getPlayer(p);
        Island is = sp == null ? null : sp.getIsland();
        return is == null ? null : is.getUniqueId();
    }

    @Override public UUID islandOf(UUID player) {
        SuperiorPlayer sp = SuperiorSkyblockAPI.getPlayer(player);
        Island is = sp == null ? null : sp.getIsland();
        return is == null ? null : is.getUniqueId();
    }

    @Override public UUID islandAt(Location l) {
        Island is = SuperiorSkyblockAPI.getIslandAt(l);
        if (is == null || is.isSpawn()) return null;
        return is.getUniqueId();
    }

    @Override public Location defaultBlockLocation(UUID id) {
        Island is = island(id);
        if (is == null) return null;
        Location c = is.getCenter(World.Environment.NORMAL);
        if (c == null) return null;
        return c.getBlock().getLocation().add(
                plugin.getConfig().getInt("superiorskyblock.decalage.x", 0),
                plugin.getConfig().getInt("superiorskyblock.decalage.y", -1),
                plugin.getConfig().getInt("superiorskyblock.decalage.z", 0));
    }

    @Override public UUID createFor(Player p) { return null; }

    @Override public boolean isLeader(Player p, UUID id) {
        Island is = island(id);
        if (is == null) return false;
        if (is.getOwner() != null && is.getOwner().getUniqueId().equals(p.getUniqueId())) return true;
        if (!plugin.getConfig().getBoolean("superiorskyblock.seul-le-chef-deplace", true)) {
            return is.isMember(SuperiorSkyblockAPI.getPlayer(p));
        }
        return false;
    }

    @Override public boolean isInside(UUID id, Location l) {
        Island is = island(id);
        return is != null && is.isInsideRange(l);
    }

    @Override public List<UUID> members(UUID id) {
        List<UUID> out = new ArrayList<>();
        Island is = island(id);
        if (is != null) for (SuperiorPlayer sp : is.getIslandMembers(true)) out.add(sp.getUniqueId());
        return out;
    }

    @Override public UUID owner(UUID id) {
        Island is = island(id);
        return is == null || is.getOwner() == null ? null : is.getOwner().getUniqueId();
    }

    @Override public String islandName(UUID id) {
        Island is = island(id);
        if (is == null) return "?";
        String n = is.getName();
        if (n == null || n.isEmpty()) n = is.getOwner() == null ? "?" : is.getOwner().getName();
        return n;
    }

    @Override public void teleport(Player p, UUID id, Location block) {
        Island is = island(id);
        if (is == null) return;
        SuperiorSkyblockAPI.getPlayer(p).teleport(is);
    }

    @Override public boolean exists(UUID id) { return island(id) != null; }
}
