package fr.blocinfini;

import fr.blocinfini.command.AdminCommand;
import fr.blocinfini.command.ObCommand;
import fr.blocinfini.config.Messages;
import fr.blocinfini.config.Registry;
import fr.blocinfini.data.DataStore;
import fr.blocinfini.game.*;
import fr.blocinfini.gui.Menus;
import fr.blocinfini.hook.DynmapHook;
import fr.blocinfini.hook.ItemsAdderHook;
import fr.blocinfini.hook.PapiExpansion;
import fr.blocinfini.hook.VaultHook;
import fr.blocinfini.island.IslandProvider;
import fr.blocinfini.island.StandaloneProvider;
import fr.blocinfini.island.SuperiorProvider;
import fr.blocinfini.listener.GameListener;
import fr.blocinfini.listener.SuperiorListener;
import fr.blocinfini.util.Log;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BlocInfini extends JavaPlugin {
    private static BlocInfini instance;
    private Messages messages;
    private Registry registry;
    private DataStore store;
    private IslandProvider islands;
    private Engine engine;
    private Quests quests;
    private Boosters boosters;
    private Guardians guardians;
    private Holograms holograms;
    private ProgressBars bars;
    private Menus menus;
    private GameListener listener;
    private DynmapHook dynmap;
    private UpdateChecker updates;
    private boolean papi;
    private int saveTask = -1;

    public static BlocInfini get() { return instance; }

    @Override
    public void onEnable() {
        long t0 = System.nanoTime();
        instance = this;
        Log.init(this);
        extractDefaults();
        getConfig().options().copyDefaults(true);
        saveConfig();

        messages = new Messages(this);
        messages.load();
        VaultHook.init();
        ItemsAdderHook.init();
        registry = new Registry(this);
        registry.load(false);
        store = new DataStore(this);
        store.loadAll();
        store.backupOnStartup();
        store.reconcile(registry);

        islands = chooseProvider();

        engine = new Engine(this);
        quests = new Quests(this);
        boosters = new Boosters(this);
        guardians = new Guardians(this);
        holograms = new Holograms(this);
        bars = new ProgressBars(this);
        menus = new Menus(this);
        dynmap = new DynmapHook(this);
        updates = new UpdateChecker(this);

        listener = new GameListener(this);
        getServer().getPluginManager().registerEvents(listener, this);
        getServer().getPluginManager().registerEvents(updates, this);
        if (islands instanceof SuperiorProvider) getServer().getPluginManager().registerEvents(new SuperiorListener(this), this);

        ObCommand ob = new ObCommand(this);
        PluginCommand c = getCommand("ob");
        if (c != null) { c.setExecutor(ob); c.setTabCompleter(ob); }
        AdminCommand adm = new AdminCommand(this);
        PluginCommand ca = getCommand("oba");
        if (ca != null) { ca.setExecutor(adm); ca.setTabCompleter(adm); }

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            papi = new PapiExpansion(this).register();
        }

        // tâches répétées
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            boosters.tick();
            guardians.tick();
            bars.tick();
        }, 40L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, holograms::tick, 40L, 40L);
        Bukkit.getScheduler().runTaskTimer(this, engine::watchdog, 200L, 100L);
        Bukkit.getScheduler().runTaskTimer(this, messages::flush, 200L, 1200L);
        Bukkit.getScheduler().runTaskTimer(this, () -> dynmap.updateAll(), 600L, 6000L);
        scheduleSave();
        updates.check();

        report(t0);

        // les autres plugins (Vault/XConomy, ItemsAdder, Dynmap) finissent de charger après nous
        Bukkit.getScheduler().runTask(this, () -> {
            boolean hadEco = VaultHook.ready();
            VaultHook.init();
            ItemsAdderHook.init();
            ItemsAdderHook.listen(this, () -> Bukkit.getScheduler().runTask(this, this::onItemsAdderData));
            if (!VaultHook.ready()) Log.warn("Aucune économie Vault trouvée : l'argent, les améliorations et le prestige payants sont désactivés.");
            else if (!hadEco) Log.success("Économie trouvée : " + VaultHook.name() + ".");
            dynmap.init();
            if (dynmap.active()) Log.success("Dynmap : calque « " + Text.strip(getConfig().getString("dynmap.calque", "Blocs Infinis")) + " » prêt.");
        });
    }

    /** ItemsAdder a fini de charger ses objets : on recharge pour vérifier les identifiants itemsadder:. */
    private void onItemsAdderData() {
        registry.load(false);
        store.reconcile(registry);
        long bad = registry.errors.stream().filter(e -> e.contains("ItemsAdder")).count();
        if (bad == 0) Log.success("ItemsAdder : objets chargés, identifiants itemsadder: vérifiés.");
        else for (String e : registry.errors) if (e.contains("ItemsAdder")) Log.warn("Config : " + e);
    }

    private IslandProvider chooseProvider() {
        String mode = getConfig().getString("mode", "auto").toLowerCase(Locale.ROOT);
        Plugin ssb = getServer().getPluginManager().getPlugin("SuperiorSkyblock2");
        boolean ok = ssb != null && ssb.isEnabled();
        if (mode.equals("superiorskyblock") && !ok) Log.warn("SuperiorSkyblock2 absent ou désactivé : passage en mode autonome.");
        if ((mode.equals("auto") || mode.equals("superiorskyblock")) && ok) return new SuperiorProvider(this);
        return new StandaloneProvider(this);
    }

    private void scheduleSave() {
        if (saveTask != -1) Bukkit.getScheduler().cancelTask(saveTask);
        long ticks = Math.max(1, getConfig().getLong("sauvegarde-minutes", 5)) * 1200L;
        saveTask = Bukkit.getScheduler().runTaskTimer(this, () -> store.saveDirty(true), ticks, ticks).getTaskId();
    }

    public void reloadAll() {
        reloadConfig();
        messages.load();
        VaultHook.init();
        ItemsAdderHook.init();
        registry.load();
        store.reconcile(registry);
        quests.resetCache();
        for (var d : store.all()) holograms.update(d);
        dynmap.init();
        scheduleSave();
    }

    @Override
    public void onDisable() {
        if (store != null) store.shutdown();
        if (holograms != null) holograms.removeAll();
        if (bars != null) bars.removeAll();
        if (guardians != null) guardians.removeAllBars();
        if (boosters != null) boosters.stopAll();
        if (messages != null) messages.flush();
    }

    // ------------------------------------------------------------------ rapports

    private static String plural(long n, String one, String many) { return n + " " + (n > 1 ? many : one); }

    private void report(long t0) {
        int withBlock = 0;
        for (var d : store.all()) if (d.hasBlock) withBlock++;
        String mode = islands instanceof SuperiorProvider ? "SuperiorSkyblock2 : un bloc au centre de chaque île"
                : "autonome : monde « " + getConfig().getString("autonome.monde", "blocinfini") + " »";
        String ia = ItemsAdderHook.status();
        Plugin dm = getServer().getPluginManager().getPlugin("dynmap");
        Log.Report r = new Log.Report("Bloc Infini " + getPluginMeta().getVersion(),
                "Paper " + Bukkit.getMinecraftVersion() + " · Java " + Runtime.version().feature())
                .section("Contenu")
                .row("Phases", plural(registry.phases.size(), "phase", "phases") + " · " + plural(registry.loot.size(), "coffre", "coffres"))
                .row("Quêtes", registry.quests.size() + " d'histoire · " + registry.dailyPool.size() + " du jour (" + registry.dailyCount + " par jour)")
                .row("Améliorations", String.valueOf(registry.upgrades.size()))
                .row("Îles", plural(store.size(), "île", "îles") + " · " + plural(withBlock, "bloc posé", "blocs posés"))
                .blank()
                .check("Configuration", registry.errors.isEmpty(), "aucune erreur", plural(registry.errors.size(), "problème", "problèmes") + ", détails ci-dessous")
                .blank()
                .section("Intégrations")
                .row("Îles", mode)
                .status("Économie", VaultHook.ready(), VaultHook.name() + " via Vault", "en attente de Vault (vérifié juste après le démarrage)", false)
                .status("Placeholders", papi, "PlaceholderAPI : %blocinfini_...%", "PlaceholderAPI non installé", false)
                .status("ItemsAdder", ItemsAdderHook.ready(), "blocs et objets itemsadder:pack:id", ia, ia.startsWith("installé"))
                .status("Dynmap", dm != null && dm.isEnabled(), "marqueurs « " + Text.strip(getConfig().getString("dynmap.calque", "Blocs Infinis")) + " »",
                        "non installé", false)
                .blank()
                .section("Réglages")
                .row("Sauvegarde", "toutes les " + getConfig().getInt("sauvegarde-minutes", 5) + " min"
                        + (getConfig().getInt("sauvegardes-quotidiennes", 7) > 0 ? " · copie zip quotidienne (" + getConfig().getInt("sauvegardes-quotidiennes", 7) + " jours)" : ""))
                .row("Gardiens", getConfig().getBoolean("gardiens.actif", true) ? "actifs" : "désactivés")
                .row("Prestige", getConfig().getBoolean("prestige.actif", true) ? "actif · maximum " + getConfig().getInt("prestige.maximum", 100) : "désactivé")
                .row("Mises à jour", getConfig().getBoolean("verifier-mises-a-jour", true) ? "vérifiées sur GitHub" : "non vérifiées");
        r.print("Prêt en " + (System.nanoTime() - t0) / 1_000_000 + " ms");
        for (String e : registry.errors) Log.warn("Config : " + e);
    }

    /** /oba version : version, mises à jour, intégrations (pratique pour demander de l'aide). */
    public void versionReport(CommandSender s) {
        Plugin dm = getServer().getPluginManager().getPlugin("dynmap");
        List<String> lines = List.of(
                "&6&l✦ Bloc Infini &f" + getPluginMeta().getVersion() + " &8— &7Paper " + Bukkit.getMinecraftVersion() + ", Java " + Runtime.version().feature(),
                "&7Mise à jour : &f" + updates.status() + " &8(" + UpdateChecker.URL + ")",
                "&7Îles : &f" + (islands instanceof SuperiorProvider ? "SuperiorSkyblock2" : "mode autonome") + " &8· &f" + store.size() + " &7île(s) chargée(s)",
                "&7Contenu : &f" + registry.phases.size() + " &7phases, &f" + registry.loot.size() + " &7coffres, &f" + registry.quests.size()
                        + " &7quêtes, &f" + registry.dailyPool.size() + " &7du jour, &f" + registry.upgrades.size() + " &7améliorations",
                "&7Configuration : " + (registry.errors.isEmpty() ? "&aaucune erreur" : "&e" + registry.errors.size() + " avertissement(s) &7(/oba reload pour les voir)"),
                "&7Économie : " + (VaultHook.ready() ? "&a" + VaultHook.name() : "&cabsente"),
                "&7PlaceholderAPI : " + (papi ? "&aactif" : "&8absent"),
                "&7ItemsAdder : " + (ItemsAdderHook.ready() ? "&a" : "&8") + ItemsAdderHook.status(),
                "&7Dynmap : " + (dynmap.active() ? "&aactif" : dm != null ? "&einstallé, calque inactif" : "&8absent"));
        for (String l : lines) s.sendMessage(Text.color(l));
    }

    /** Copie les fichiers par défaut (liste dans defauts.txt). Les dossiers déjà présents ne sont pas touchés. */
    private void extractDefaults() {
        List<String> files = new ArrayList<>();
        try (InputStream in = getResource("defauts.txt")) {
            if (in == null) return;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) if (!line.isBlank()) files.add(line.trim());
        } catch (Exception e) { return; }
        File root = getDataFolder();
        boolean firstPhases = !new File(root, "phases").exists();
        boolean firstLoot = !new File(root, "coffres").exists();
        boolean firstQuests = !new File(root, "quetes").exists();
        for (String f : files) {
            File out = new File(root, f);
            if (f.equals("LISEZMOI.txt")) { saveResource(f, true); continue; } // documentation : toujours à jour
            if (out.exists()) continue;
            if (f.startsWith("phases/") && !firstPhases) continue;
            if (f.startsWith("coffres/") && !firstLoot) continue;
            if (f.startsWith("quetes/") && !firstQuests) continue;
            saveResource(f, false);
        }
    }

    public Messages messages() { return messages; }
    public Registry registry() { return registry; }
    public DataStore store() { return store; }
    public IslandProvider islands() { return islands; }
    public Engine engine() { return engine; }
    public Quests quests() { return quests; }
    public Boosters boosters() { return boosters; }
    public Guardians guardians() { return guardians; }
    public Holograms holograms() { return holograms; }
    public ProgressBars bars() { return bars; }
    public Menus menus() { return menus; }
    public GameListener listeners() { return listener; }
    public DynmapHook dynmap() { return dynmap; }
    public UpdateChecker updates() { return updates; }
}
