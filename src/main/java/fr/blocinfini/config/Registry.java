package fr.blocinfini.config;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.hook.ItemsAdderHook;
import fr.blocinfini.model.*;
import fr.blocinfini.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.util.*;

/** Charge les phases, coffres, quêtes et améliorations depuis les dossiers de config. */
public final class Registry {
    private final BlocInfini plugin;
    public final List<Phase> phases = new ArrayList<>();
    public final Map<String, LootTable> loot = new LinkedHashMap<>();
    public final Map<String, Quest> quests = new LinkedHashMap<>();
    public final Map<String, Quest> dailyPool = new LinkedHashMap<>();
    public final Map<String, Upgrade> upgrades = new LinkedHashMap<>();
    public int dailyCount = 3;
    public final List<String> errors = new ArrayList<>();
    /** Vrai si aucune phase n'a pu être chargée (phase de secours utilisée). */
    public boolean fallback;
    /** Identifiants itemsadder: utilisés alors qu'ItemsAdder n'est pas actif. */
    public int iaUnavailable;

    public Registry(BlocInfini plugin) { this.plugin = plugin; }

    public void load() { load(true); }

    /** Recharge tout ; verbose = afficher les erreurs de config dans la console. */
    public void load(boolean verbose) {
        phases.clear(); loot.clear(); quests.clear(); dailyPool.clear(); upgrades.clear(); errors.clear();
        fallback = false;
        iaUnavailable = 0;
        loadLoot();
        loadPhases();
        loadQuests();
        loadUpgrades();
        if (iaUnavailable > 0) errors.add(iaUnavailable + " bloc(s)/objet(s) ItemsAdder utilisé(s) alors qu'ItemsAdder n'est pas actif ("
                + ItemsAdderHook.status() + ") : les blocs sont remplacés par de la pierre et les objets ne sont pas donnés.");
        if (verbose) for (String e : errors) fr.blocinfini.util.Log.warn("Config : " + e);
    }

    /** Vérifie un identifiant itemsadder: (bloc = doit être un bloc ItemsAdder). */
    private boolean checkIa(String id, boolean block, String where) {
        if (!ItemsAdderHook.ready()) { iaUnavailable++; return true; }
        boolean ok = block ? ItemsAdderHook.isBlock(id) : ItemsAdderHook.exists(id);
        if (!ok) errors.add("[" + where + "] " + (block ? "bloc" : "objet") + " ItemsAdder inconnu : " + id);
        return ok;
    }

    private List<File> ymls(String folder) {
        List<File> out = new ArrayList<>();
        File d = new File(plugin.getDataFolder(), folder);
        collect(d, out);
        out.sort(Comparator.comparing(File::getPath));
        return out;
    }

    private void collect(File d, List<File> out) {
        File[] fs = d.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) collect(f, out);
            else if (f.getName().endsWith(".yml")) out.add(f);
        }
    }

    private static <E extends Enum<E>> E enumOf(Class<E> c, String s) {
        if (s == null) return null;
        try { return Enum.valueOf(c, s.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_')); }
        catch (Exception e) { return null; }
    }

    private boolean validBlock(String id, String where) {
        if (ItemsAdderHook.isIa(id)) return checkIa(id, true, where);
        Material m = Material.matchMaterial(id);
        if (m == null || !m.isBlock()) { errors.add("[" + where + "] bloc inconnu : " + id); return false; }
        return true;
    }

    // ---------------------------------------------------------------- coffres
    private void loadLoot() {
        for (File f : ymls("coffres")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            for (String k : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(k);
                if (s == null || !s.getBoolean("actif", true)) continue;
                LootTable t = new LootTable();
                t.key = k;
                t.name = s.getString("nom", k);
                t.rank = s.getInt("rang", loot.size());
                t.container = ItemBuilder.mat(s.getString("conteneur", "CHEST"), Material.CHEST);
                t.minItems = s.getInt("objets-min", 3);
                t.maxItems = Math.max(t.minItems, s.getInt("objets-max", 6));
                t.announce = s.getBoolean("annonce", false);
                t.money = s.getDouble("argent", 0);
                String part = s.getString("particule");
                if (part != null) t.particle = enumOf(Particle.class, part);
                String snd = s.getString("son");
                if (snd != null) t.sound = sound(snd);
                for (ItemSpec is : ItemSpec.list(s, "objets")) {
                    if (!validItem(is.id, "coffres/" + k)) continue;
                    t.items.add(is, is.weight);
                }
                if (t.items.isEmpty()) errors.add("[coffres/" + k + "] aucun objet");
                loot.put(k, t);
            }
        }
    }

    private boolean validItem(String id, String where) {
        if (ItemsAdderHook.isIa(id)) return checkIa(id, false, where);
        Material m = Material.matchMaterial(id);
        if (m == null || !m.isItem() || m.isAir()) { errors.add("[" + where + "] objet inconnu : " + id); return false; }
        return true;
    }

    public static Sound sound(String s) {
        if (s == null || s.isEmpty()) return null;
        Sound snd = org.bukkit.Registry.SOUNDS.get(NamespacedKey.minecraft(s.toLowerCase(Locale.ROOT).replace('_', '.')));
        if (snd != null) return snd;
        try { return Sound.valueOf(s.toUpperCase(Locale.ROOT)); } catch (Exception e) { return null; }
    }

    // ---------------------------------------------------------------- phases
    private void loadPhases() {
        for (File f : ymls("phases")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            for (String k : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(k);
                if (s == null || !s.getBoolean("actif", true)) continue;
                String where = "phases/" + k;
                Phase p = new Phase();
                p.key = k;
                p.order = s.getInt("ordre", 1000 + phases.size());
                p.name = s.getString("nom", k);
                p.color = s.getString("couleur", "&f");
                p.description = s.getStringList("description");
                p.icon = ItemBuilder.mat(s.getString("icone"), Material.GRASS_BLOCK);
                p.required = Math.max(1, s.getLong("blocs-requis", 500));
                String biome = s.getString("biome");
                if (biome != null && !biome.isEmpty()) {
                    p.biome = Registry2.biome(biome);
                    if (p.biome == null) errors.add("[" + where + "] biome inconnu : " + biome);
                }
                p.moneyPerBlock = s.getDouble("argent-par-bloc", -1);
                p.xpPerBlock = s.getInt("xp-par-bloc", -1);
                p.sealBlock = s.getString("bloc-sceau", "BEDROCK");
                p.enterMessage = s.getStringList("message-entree");
                ConfigurationSection b = s.getConfigurationSection("blocs");
                if (b != null) for (String id : b.getKeys(false)) {
                    if (validBlock(id, where)) p.blocks.add(id, b.getDouble(id));
                }
                if (p.blocks.isEmpty()) { errors.add("[" + where + "] aucun bloc valide, phase ignorée"); continue; }
                ConfigurationSection c = s.getConfigurationSection("coffres");
                if (c != null) {
                    p.chestChance = c.getDouble("chance", 0);
                    ConfigurationSection tb = c.getConfigurationSection("tables");
                    if (tb != null) for (String t : tb.getKeys(false)) {
                        if (!loot.containsKey(t)) { errors.add("[" + where + "] table de coffre inconnue : " + t); continue; }
                        p.chestTables.add(t, tb.getDouble(t));
                    }
                }
                ConfigurationSection m = s.getConfigurationSection("mobs");
                if (m != null) {
                    p.mobChance = m.getDouble("chance", 0);
                    ConfigurationSection ml = m.getConfigurationSection("liste");
                    if (ml != null) for (String t : ml.getKeys(false)) {
                        EntityType et = enumOf(EntityType.class, t);
                        if (et == null || !et.isAlive() || !et.isSpawnable()) { errors.add("[" + where + "] mob inconnu : " + t); continue; }
                        p.mobs.add(et, ml.getDouble(t));
                    }
                }
                p.guardian = guardian(s.getConfigurationSection("gardien"), where);
                p.completeRewards = Rewards.from(s.getConfigurationSection("recompenses"));
                phases.add(p);
            }
        }
        phases.sort(Comparator.comparingInt(ph -> ph.order));
        for (int i = 0; i < phases.size(); i++) phases.get(i).index = i;
        if (phases.isEmpty()) {
            fallback = true;
            errors.add("Aucune phase chargée ! Une phase de secours est utilisée (la progression des îles n'est pas modifiée).");
            Phase p = new Phase();
            p.key = "secours"; p.name = "&7Secours"; p.description = List.of(); p.icon = Material.DIRT; p.required = 100;
            p.blocks.add("DIRT", 1); p.enterMessage = List.of();
            phases.add(p);
        }
    }

    private Guardian guardian(ConfigurationSection s, String where) {
        if (s == null || !s.getBoolean("actif", true)) return null;
        Guardian g = new Guardian();
        g.enabled = true;
        g.type = enumOf(EntityType.class, s.getString("type", "ZOMBIE"));
        if (g.type == null || !g.type.isAlive()) { errors.add("[" + where + "] type de gardien inconnu"); return null; }
        g.name = s.getString("nom", "&cGardien");
        g.health = s.getDouble("vie", 100);
        g.damage = s.getDouble("degats", 0);
        g.speed = s.getDouble("vitesse", 0);
        g.armor = s.getDouble("armure", 0);
        g.barColor = s.getString("couleur-barre", "RED");
        g.equipment = new EnumMap<>(EquipmentSlot.class);
        ConfigurationSection eq = s.getConfigurationSection("equipement");
        if (eq != null) {
            Map<String, EquipmentSlot> slots = Map.of("casque", EquipmentSlot.HEAD, "plastron", EquipmentSlot.CHEST,
                    "jambieres", EquipmentSlot.LEGS, "bottes", EquipmentSlot.FEET, "main", EquipmentSlot.HAND, "main-gauche", EquipmentSlot.OFF_HAND);
            for (String k : eq.getKeys(false)) {
                EquipmentSlot sl = slots.get(k.toLowerCase(Locale.ROOT));
                if (sl != null) g.equipment.put(sl, eq.getString(k));
            }
        }
        g.effects = new ArrayList<>();
        for (String e : s.getStringList("effets")) {
            String[] p = e.split(":");
            PotionEffectType t = org.bukkit.Registry.EFFECT.get(NamespacedKey.minecraft(p[0].trim().toLowerCase(Locale.ROOT)));
            if (t == null) { errors.add("[" + where + "] effet inconnu : " + p[0]); continue; }
            int amp = p.length > 1 ? Integer.parseInt(p[1].trim()) - 1 : 0;
            g.effects.add(new PotionEffect(t, PotionEffect.INFINITE_DURATION, Math.max(0, amp), false, true));
        }
        g.minions = new ArrayList<>();
        for (String r : s.getStringList("renforts.mobs")) {
            EntityType et = enumOf(EntityType.class, r);
            if (et != null && et.isAlive()) g.minions.add(et);
        }
        g.minionEverySeconds = s.getInt("renforts.toutes-les-secondes", 20);
        g.rewards = Rewards.from(s.getConfigurationSection("recompenses"));
        g.chest = s.getString("coffre");
        if (g.chest != null && !loot.containsKey(g.chest)) { errors.add("[" + where + "] coffre du gardien inconnu : " + g.chest); g.chest = null; }
        return g;
    }

    // ---------------------------------------------------------------- quêtes
    private void loadQuests() {
        for (File f : ymls("quetes")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            boolean daily = y.getBoolean("quotidiennes", false);
            if (daily) dailyCount = y.getInt("nombre-par-jour", 3);
            ConfigurationSection root = y.getConfigurationSection("quetes");
            if (root == null) continue;
            int order = 0;
            for (String k : root.getKeys(false)) {
                ConfigurationSection s = root.getConfigurationSection(k);
                if (s == null || !s.getBoolean("actif", true)) continue;
                Quest q = new Quest();
                q.key = k;
                q.daily = daily;
                q.order = order++;
                q.name = s.getString("nom", k);
                q.icon = ItemBuilder.mat(s.getString("icone"), Material.PAPER);
                q.description = s.getStringList("description");
                q.type = enumOf(Quest.Type.class, s.getString("type"));
                if (q.type == null) { errors.add("[quetes/" + k + "] type inconnu : " + s.getString("type")); continue; }
                q.target = s.getString("cible", "");
                q.amount = Math.max(1, s.getLong("objectif", 1));
                q.phaseRequired = s.getInt("phase-requise", 1);
                q.rewards = Rewards.from(s.getConfigurationSection("recompenses"));
                (daily ? dailyPool : quests).put(k, q);
            }
        }
    }

    // ---------------------------------------------------------------- améliorations
    private void loadUpgrades() {
        File f = new File(plugin.getDataFolder(), "ameliorations.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        ConfigurationSection root = y.getConfigurationSection("ameliorations");
        if (root == null) return;
        for (String k : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(k);
            if (s == null || !s.getBoolean("actif", true)) continue;
            Upgrade u = new Upgrade();
            u.key = k;
            u.name = s.getString("nom", k);
            u.icon = ItemBuilder.mat(s.getString("icone"), Material.EXPERIENCE_BOTTLE);
            u.description = s.getStringList("description");
            u.effect = enumOf(Upgrade.Effect.class, s.getString("effet"));
            u.slot = s.getInt("case", -1);
            if (u.effect == null) { errors.add("[ameliorations/" + k + "] effet inconnu : " + s.getString("effet")); continue; }
            u.levels = new ArrayList<>();
            List<Map<?, ?>> lv = s.getMapList("niveaux");
            for (Map<?, ?> m : lv) {
                u.levels.add(new Upgrade.Level(num(m.get("prix")), num(m.get("valeur")),
                        (int) num(m.get("phase-requise")), (int) num(m.get("prestige-requis"))));
            }
            if (u.levels.isEmpty()) { errors.add("[ameliorations/" + k + "] aucun niveau"); continue; }
            upgrades.put(k, u);
        }
    }

    private static double num(Object o) {
        if (o == null) return 0;
        try { return Double.parseDouble(String.valueOf(o).replace(',', '.')); } catch (Exception e) { return 0; }
    }

    public Phase phase(int index) {
        return phases.get(Math.max(0, Math.min(index, phases.size() - 1)));
    }

    public Phase phase(String key) {
        for (Phase p : phases) if (p.key.equalsIgnoreCase(key)) return p;
        return null;
    }

    public Upgrade upgradeByEffect(Upgrade.Effect e) {
        for (Upgrade u : upgrades.values()) if (u.effect == e) return u;
        return null;
    }

    /** Petite aide pour les biomes (registre Paper). */
    static final class Registry2 {
        static Biome biome(String s) {
            Biome b = org.bukkit.Registry.BIOME.get(NamespacedKey.minecraft(s.trim().toLowerCase(Locale.ROOT)));
            if (b != null) return b;
            try { return Biome.valueOf(s.trim().toUpperCase(Locale.ROOT)); } catch (Exception e) { return null; }
        }
    }
}
