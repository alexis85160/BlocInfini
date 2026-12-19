package fr.blocinfini.island;

import fr.blocinfini.BlocInfini;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Mode autonome : chaque joueur reçoit son bloc dans un monde vide, sur une grille. */
public final class StandaloneProvider implements IslandProvider {
    private final BlocInfini plugin;
    private final File file;
    // cartes concurrentes : les placeholders peuvent être lus depuis un autre fil
    private final Map<UUID, Integer> indexOf = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> byIndex = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> team = new ConcurrentHashMap<>();
    private World world;
    private int spacing, height, perRow;

    public StandaloneProvider(BlocInfini plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "donnees/autonome.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        if (y.isConfigurationSection("iles")) {
            for (String k : y.getConfigurationSection("iles").getKeys(false)) {
                try {
                    UUID id = UUID.fromString(k);
                    int idx = y.getInt("iles." + k + ".index");
                    indexOf.put(id, idx);
                    byIndex.put(idx, id);
                    Set<UUID> t = ConcurrentHashMap.newKeySet();
                    for (String m : y.getStringList("iles." + k + ".equipe")) t.add(UUID.fromString(m));
                    team.put(id, t);
                } catch (IllegalArgumentException e) {
                    fr.blocinfini.util.Log.warn("donnees/autonome.yml : entrée invalide ignorée (" + k + ").");
                }
            }
        }
        spacing = plugin.getConfig().getInt("autonome.espacement", 300);
        height = plugin.getConfig().getInt("autonome.hauteur", 100);
        perRow = 200;
        String wn = plugin.getConfig().getString("autonome.monde", "blocinfini");
        world = Bukkit.getWorld(wn);
        if (world == null) {
            world = new WorldCreator(wn).generator(new VoidGenerator()).environment(World.Environment.NORMAL).createWorld();
        }
        if (world != null) {
            world.setSpawnLocation(0, height + 1, 0);
            world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
            world.setGameRule(GameRule.KEEP_INVENTORY, plugin.getConfig().getBoolean("autonome.garder-inventaire", true));
        }
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        indexOf.forEach((id, idx) -> {
            y.set("iles." + id + ".index", idx);
            List<String> t = new ArrayList<>();
            for (UUID m : team.getOrDefault(id, Set.of())) t.add(m.toString());
            y.set("iles." + id + ".equipe", t);
        });
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning(e.getMessage()); }
    }

    @Override public String name() { return "autonome"; }

    @Override public UUID islandOf(UUID player) {
        if (indexOf.containsKey(player)) return player;
        for (Map.Entry<UUID, Set<UUID>> e : team.entrySet()) if (e.getValue().contains(player)) return e.getKey();
        return null;
    }

    private int cellOf(Location l) {
        int cx = Math.floorDiv(l.getBlockX() + spacing / 2, spacing);
        int cz = Math.floorDiv(l.getBlockZ() + spacing / 2, spacing);
        if (cx < 0 || cz < 0 || cx >= perRow) return -1;
        return cz * perRow + cx;
    }

    @Override public UUID islandAt(Location l) {
        if (world == null || !l.getWorld().equals(world)) return null;
        int c = cellOf(l);
        return c < 0 ? null : byIndex.get(c);
    }

    private Location center(int idx) {
        return new Location(world, (idx % perRow) * spacing, height, (idx / perRow) * spacing);
    }

    @Override public Location defaultBlockLocation(UUID id) {
        Integer idx = indexOf.get(id);
        return idx == null || world == null ? null : center(idx);
    }

    @Override public UUID createFor(Player p) {
        UUID cur = islandOf(p);
        if (cur != null) return cur;
        int idx = 1; // la case 0 reste vide (spawn du monde)
        while (byIndex.containsKey(idx)) idx++;
        indexOf.put(p.getUniqueId(), idx);
        byIndex.put(idx, p.getUniqueId());
        team.put(p.getUniqueId(), ConcurrentHashMap.newKeySet());
        save();
        return p.getUniqueId();
    }

    public boolean addMember(UUID island, UUID player) {
        if (!indexOf.containsKey(island)) return false;
        team.computeIfAbsent(island, k -> ConcurrentHashMap.newKeySet()).add(player);
        save();
        return true;
    }

    public boolean removeMember(UUID island, UUID player) {
        Set<UUID> t = team.get(island);
        boolean r = t != null && t.remove(player);
        if (r) save();
        return r;
    }

    @Override public boolean isLeader(Player p, UUID id) { return p.getUniqueId().equals(id); }

    @Override public boolean isInside(UUID id, Location l) { return id.equals(islandAt(l)); }

    @Override public List<UUID> members(UUID id) {
        List<UUID> l = new ArrayList<>();
        l.add(id);
        l.addAll(team.getOrDefault(id, Set.of()));
        return l;
    }

    @Override public UUID owner(UUID id) { return id; }

    @Override public String islandName(UUID id) {
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? "?" : n;
    }

    @Override public void teleport(Player p, UUID id, Location block) {
        Location l = block == null ? defaultBlockLocation(id) : block;
        if (l == null) return;
        p.teleport(l.clone().add(0.5, 1, 0.5));
    }

    @Override public boolean exists(UUID id) { return indexOf.containsKey(id); }

    public World world() { return world; }
}
