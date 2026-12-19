package fr.blocinfini.data;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.*;

/** Progression d'une île (partagée par tous ses membres). */
public final class IslandData {
    /** Version du format des fichiers donnees/iles/*.yml. */
    public static final int FORMAT = 2;

    public final UUID id;
    public String name = "";
    public UUID owner;
    public String world;
    public int x, y, z;
    public boolean hasBlock;
    public boolean supportBarrier; // barrière posée sous le bloc (sable, gravier...) à retirer ensuite

    public int phase;            // index de la phase actuelle (0 = première)
    public String phaseKey;      // clé de la phase actuelle : retrouve la bonne phase si l'ordre change
    public long blocksInPhase;
    public long totalBlocks;
    public boolean finished;     // dernière phase terminée -> prestige possible
    public int prestige;
    public int cycles;           // nombre de fois où la dernière phase a été bouclée

    public boolean guardianActive;
    public UUID guardianEntity;

    public long chestsOpened, mobsKilled, guardiansKilled;
    public double moneyEarned;

    public final Map<String, Integer> upgrades = new HashMap<>();
    public final Map<String, Long> questProgress = new HashMap<>();
    public final Set<String> questsClaimed = new HashSet<>();
    public String dailyDate = "";
    public final Map<String, Long> dailyProgress = new HashMap<>();
    public final Set<String> dailyClaimed = new HashSet<>();
    public final Set<Integer> milestones = new HashSet<>();
    /** Blocs cassés par chaque membre (classement interne de l'île). */
    public final Map<UUID, Long> contributions = new java.util.concurrent.ConcurrentHashMap<>();

    public transient volatile boolean dirty;

    public IslandData(UUID id) { this.id = id; }

    public Location blockLocation() {
        if (!hasBlock || world == null) return null;
        World w = Bukkit.getWorld(world);
        return w == null ? null : new Location(w, x, y, z);
    }

    public void setBlock(Location l) {
        if (l == null) { hasBlock = false; return; }
        world = l.getWorld().getName();
        x = l.getBlockX(); y = l.getBlockY(); z = l.getBlockZ();
        hasBlock = true;
        dirty = true;
    }

    public String key() { return hasBlock ? key(world, x, y, z) : null; }

    public static String key(String w, int x, int y, int z) { return w + ";" + x + ";" + y + ";" + z; }

    public static String key(Location l) { return key(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ()); }

    public int upgrade(String k) { return upgrades.getOrDefault(k, 0); }

    public long score() { return prestige * 10_000_000L + totalBlocks; }

    public long contribution(UUID player) { return contributions.getOrDefault(player, 0L); }

    /** Les meilleurs contributeurs de l'île, du plus grand au plus petit. */
    public List<Map.Entry<UUID, Long>> topContributors(int n) {
        List<Map.Entry<UUID, Long>> l = new ArrayList<>(contributions.entrySet());
        l.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        return l.subList(0, Math.min(n, l.size()));
    }

    public void save(YamlConfiguration y) {
        y.set("version", FORMAT);
        y.set("nom", name);
        y.set("chef", owner == null ? null : owner.toString());
        if (hasBlock) {
            y.set("bloc.monde", world); y.set("bloc.x", x); y.set("bloc.y", this.y); y.set("bloc.z", z);
            if (supportBarrier) y.set("bloc.support", true);
        }
        y.set("phase", phase);
        y.set("phase-cle", phaseKey);
        y.set("blocs-phase", blocksInPhase);
        y.set("blocs-total", totalBlocks);
        y.set("termine", finished);
        y.set("prestige", prestige);
        y.set("cycles", cycles);
        y.set("gardien.actif", guardianActive);
        y.set("gardien.entite", guardianEntity == null ? null : guardianEntity.toString());
        y.set("stats.coffres", chestsOpened);
        y.set("stats.mobs", mobsKilled);
        y.set("stats.gardiens", guardiansKilled);
        y.set("stats.argent", moneyEarned);
        y.set("ameliorations", null);
        upgrades.forEach((k, v) -> y.set("ameliorations." + k, v));
        y.set("quetes.progression", null);
        questProgress.forEach((k, v) -> y.set("quetes.progression." + k, v));
        y.set("quetes.terminees", new ArrayList<>(questsClaimed));
        y.set("quotidiennes.date", dailyDate);
        y.set("quotidiennes.progression", null);
        dailyProgress.forEach((k, v) -> y.set("quotidiennes.progression." + k, v));
        y.set("quotidiennes.terminees", new ArrayList<>(dailyClaimed));
        y.set("paliers", new ArrayList<>(milestones));
        y.set("contributions", null);
        contributions.forEach((k, v) -> y.set("contributions." + k, v));
    }

    public static IslandData load(UUID id, YamlConfiguration y) {
        IslandData d = new IslandData(id);
        d.name = y.getString("nom", "");
        String o = y.getString("chef");
        if (o != null) try { d.owner = UUID.fromString(o); } catch (Exception ignored) {}
        if (y.isConfigurationSection("bloc")) {
            d.world = y.getString("bloc.monde");
            d.x = y.getInt("bloc.x"); d.y = y.getInt("bloc.y"); d.z = y.getInt("bloc.z");
            d.hasBlock = d.world != null;
            d.supportBarrier = y.getBoolean("bloc.support");
        }
        d.phase = Math.max(0, y.getInt("phase"));
        d.phaseKey = y.getString("phase-cle");
        d.blocksInPhase = y.getLong("blocs-phase");
        d.totalBlocks = y.getLong("blocs-total");
        d.finished = y.getBoolean("termine");
        d.prestige = y.getInt("prestige");
        d.cycles = y.getInt("cycles");
        d.guardianActive = y.getBoolean("gardien.actif");
        String ge = y.getString("gardien.entite");
        if (ge != null) try { d.guardianEntity = UUID.fromString(ge); } catch (Exception ignored) {}
        d.chestsOpened = y.getLong("stats.coffres");
        d.mobsKilled = y.getLong("stats.mobs");
        d.guardiansKilled = y.getLong("stats.gardiens");
        d.moneyEarned = y.getDouble("stats.argent");
        ConfigurationSection s = y.getConfigurationSection("ameliorations");
        if (s != null) for (String k : s.getKeys(false)) d.upgrades.put(k, s.getInt(k));
        s = y.getConfigurationSection("quetes.progression");
        if (s != null) for (String k : s.getKeys(false)) d.questProgress.put(k, s.getLong(k));
        d.questsClaimed.addAll(y.getStringList("quetes.terminees"));
        d.dailyDate = y.getString("quotidiennes.date", "");
        s = y.getConfigurationSection("quotidiennes.progression");
        if (s != null) for (String k : s.getKeys(false)) d.dailyProgress.put(k, s.getLong(k));
        d.dailyClaimed.addAll(y.getStringList("quotidiennes.terminees"));
        d.milestones.addAll(y.getIntegerList("paliers"));
        s = y.getConfigurationSection("contributions");
        if (s != null) for (String k : s.getKeys(false)) {
            try { d.contributions.put(UUID.fromString(k), s.getLong(k)); } catch (IllegalArgumentException ignored) {}
        }
        return d;
    }
}
