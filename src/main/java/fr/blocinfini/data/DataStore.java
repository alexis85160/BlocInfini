package fr.blocinfini.data;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.config.Registry;
import fr.blocinfini.model.Phase;
import fr.blocinfini.util.Log;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Toutes les îles sont gardées en mémoire ; sauvegarde régulière en YAML (un fichier par île).
 * Les écritures passent par un seul fil dédié, dans l'ordre, et chaque fichier est écrit
 * à côté puis remplacé d'un coup : une coupure de courant ne peut pas laisser un fichier à moitié écrit.
 */
public final class DataStore {
    private static final long TOP_CACHE_MS = 10_000;

    private final BlocInfini plugin;
    private final File dir;
    private final File backupDir;
    private final Map<UUID, IslandData> islands = new ConcurrentHashMap<>();
    private final Map<String, UUID> byBlock = new ConcurrentHashMap<>();
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "BlocInfini-sauvegarde");
        t.setDaemon(true);
        return t;
    });
    private volatile List<IslandData> ranking = List.of();
    private volatile long rankingAt;

    public DataStore(BlocInfini plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "donnees/iles");
        this.backupDir = new File(plugin.getDataFolder(), "donnees/sauvegardes");
        dir.mkdirs();
    }

    // ------------------------------------------------------------------ chargement

    public void loadAll() {
        islands.clear();
        byBlock.clear();
        File[] leftovers = dir.listFiles((d, n) -> n.endsWith(".tmp"));
        if (leftovers != null) for (File f : leftovers) f.delete();
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) return;
        int bad = 0;
        for (File f : files) {
            try {
                UUID id = UUID.fromString(f.getName().substring(0, f.getName().length() - 4));
                YamlConfiguration y = new YamlConfiguration();
                y.load(f);
                IslandData d = IslandData.load(id, y);
                islands.put(id, d);
                if (d.hasBlock) byBlock.put(d.key(), id);
            } catch (Exception e) {
                bad++;
                Log.warn("Fichier d'île illisible, ignoré : " + f.getName() + " (" + e.getMessage() + ")");
            }
        }
        if (bad > 0) Log.warn(bad + " fichier(s) d'île illisible(s) : une copie existe dans donnees/sauvegardes/.");
        rankingAt = 0;
    }

    /**
     * Remet chaque île sur la bonne phase après un chargement ou un /oba reload :
     * si une phase a été ajoutée, retirée ou déplacée, l'île garde la phase qu'elle jouait.
     */
    public void reconcile(Registry registry) {
        int max = registry.phases.size() - 1;
        for (IslandData d : islands.values()) {
            Phase byKey = d.phaseKey == null ? null : registry.phase(d.phaseKey);
            if (byKey != null) {
                if (byKey.index != d.phase) { d.phase = byKey.index; d.dirty = true; }
                continue;
            }
            if (d.phase > max) { d.phase = Math.max(0, max); d.dirty = true; }
            if (!registry.fallback) {
                String key = registry.phase(d.phase).key;
                if (!key.equals(d.phaseKey)) { d.phaseKey = key; d.dirty = true; }
            }
        }
    }

    // ------------------------------------------------------------------ accès

    public Collection<IslandData> all() { return islands.values(); }

    public int size() { return islands.size(); }

    public IslandData get(UUID id) { return id == null ? null : islands.get(id); }

    public IslandData getOrCreate(UUID id) {
        return islands.computeIfAbsent(id, k -> { IslandData d = new IslandData(k); d.dirty = true; return d; });
    }

    public IslandData atBlock(Location l) {
        if (l == null || l.getWorld() == null) return null;
        UUID id = byBlock.get(IslandData.key(l));
        return id == null ? null : islands.get(id);
    }

    public void moveBlock(IslandData d, Location l) {
        if (d.hasBlock) byBlock.remove(d.key());
        d.setBlock(l);
        if (l != null) byBlock.put(d.key(), d.id);
        d.supportBarrier = false;
        d.dirty = true;
    }

    public void delete(UUID id) {
        IslandData d = islands.remove(id);
        if (d != null && d.hasBlock) byBlock.remove(d.key());
        rankingAt = 0;
        run(() -> {
            try { Files.deleteIfExists(new File(dir, id + ".yml").toPath()); }
            catch (IOException e) { Log.warn("Suppression impossible pour l'île " + id + " : " + e.getMessage()); }
        }, plugin.isEnabled());
    }

    // ------------------------------------------------------------------ sauvegarde

    /** Sauvegarde les îles modifiées ; async = sans attendre la fin de l'écriture. */
    public void saveDirty(boolean async) {
        Map<IslandData, String> snap = new LinkedHashMap<>();
        for (IslandData d : islands.values()) {
            if (!d.dirty) continue;
            YamlConfiguration y = new YamlConfiguration();
            d.save(y);
            d.dirty = false;
            snap.put(d, y.saveToString());
        }
        boolean backup = plugin.getConfig().getInt("sauvegardes-quotidiennes", 7) > 0;
        if (snap.isEmpty() && !backup) return;
        run(() -> {
            snap.forEach(this::write);
            if (backup) backupIfNeeded();
        }, async && plugin.isEnabled());
    }

    public void saveAll() {
        for (IslandData d : islands.values()) d.dirty = true;
        saveDirty(false);
    }

    /** À l'arrêt du serveur : tout écrire, puis fermer le fil de sauvegarde. */
    public void shutdown() {
        saveAll();
        io.shutdown();
        try {
            if (!io.awaitTermination(20, TimeUnit.SECONDS)) Log.warn("La sauvegarde des îles a pris plus de 20 s.");
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** Exécute la tâche sur le fil de sauvegarde ; async = false : on attend qu'elle soit finie. */
    private void run(Runnable task, boolean async) {
        if (io.isShutdown()) { task.run(); return; }
        Future<?> f = io.submit(() -> {
            try { task.run(); }
            catch (Throwable t) { Log.error("Erreur pendant la sauvegarde des îles", t); }
        });
        if (async) return;
        try { f.get(30, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        catch (Exception e) { Log.warn("Sauvegarde des îles trop lente : " + e.getMessage()); }
    }

    private void write(IslandData d, String text) {
        Path target = new File(dir, d.id + ".yml").toPath();
        Path tmp = new File(dir, d.id + ".yml.tmp").toPath();
        try {
            if (!islands.containsKey(d.id)) return; // île supprimée entre-temps
            Files.writeString(tmp, text, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            d.dirty = true; // on réessaiera à la prochaine sauvegarde
            Log.warnOnce("save-" + d.id, 300_000, "Sauvegarde impossible pour l'île " + d.name + " (" + d.id + ") : " + e.getMessage());
        }
    }

    /** Copie du jour dès le démarrage (avant toute écriture : garde l'état d'avant une mise à jour). */
    public void backupOnStartup() {
        if (plugin.getConfig().getInt("sauvegardes-quotidiennes", 7) > 0) run(this::backupIfNeeded, true);
    }

    /** Une copie zip par jour de donnees/ (îles + mode autonome) ; garde les N dernières. */
    private void backupIfNeeded() {
        int keep = plugin.getConfig().getInt("sauvegardes-quotidiennes", 7);
        if (keep <= 0) return;
        backupDir.mkdirs();
        File zip = new File(backupDir, LocalDate.now() + ".zip");
        if (zip.exists()) return;
        File tmp = new File(backupDir, LocalDate.now() + ".zip.tmp");
        try (OutputStream out = Files.newOutputStream(tmp.toPath()); ZipOutputStream z = new ZipOutputStream(out)) {
            File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
            if (files != null) for (File f : files) add(z, f, "iles/" + f.getName());
            File standalone = new File(plugin.getDataFolder(), "donnees/autonome.yml");
            if (standalone.exists()) add(z, standalone, "autonome.yml");
        } catch (IOException e) {
            tmp.delete();
            Log.warnOnce("backup", 3_600_000, "Copie de sauvegarde impossible : " + e.getMessage());
            return;
        }
        if (!tmp.renameTo(zip)) { tmp.delete(); return; }
        File[] all = backupDir.listFiles((d, n) -> n.endsWith(".zip"));
        if (all != null && all.length > keep) {
            Arrays.sort(all, Comparator.comparing(File::getName));
            for (int i = 0; i < all.length - keep; i++) all[i].delete();
        }
    }

    private static void add(ZipOutputStream z, File f, String name) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        Files.copy(f.toPath(), z);
        z.closeEntry();
    }

    // ------------------------------------------------------------------ classement

    /** Classement complet (gardé en cache quelques secondes ; utilisable depuis n'importe quel fil). */
    public List<IslandData> ranking() {
        long now = System.currentTimeMillis();
        List<IslandData> r = ranking;
        boolean main = Bukkit.isPrimaryThread();
        if (now - rankingAt < TOP_CACHE_MS || (!main && !r.isEmpty())) return r;
        List<IslandData> l = new ArrayList<>(islands.values());
        l.removeIf(d -> d.totalBlocks <= 0 || (main && !plugin.islands().exists(d.id)));
        l.sort((a, b) -> {
            int c = Long.compare(b.score(), a.score());
            return c != 0 ? c : a.name.compareToIgnoreCase(b.name);
        });
        r = Collections.unmodifiableList(l);
        ranking = r;
        if (main) rankingAt = now;
        return r;
    }

    public List<IslandData> top(int n) {
        List<IslandData> r = ranking();
        return r.subList(0, Math.max(0, Math.min(n, r.size())));
    }

    /** Place de l'île dans le classement (1 = première), 0 si elle n'y est pas. */
    public int rank(UUID id) {
        List<IslandData> r = ranking();
        for (int i = 0; i < r.size(); i++) if (r.get(i).id.equals(id)) return i + 1;
        return 0;
    }
}
