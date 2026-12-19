package fr.blocinfini.game;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.api.BlocInfiniBreakEvent;
import fr.blocinfini.api.PhaseChangeEvent;
import fr.blocinfini.api.PrestigeEvent;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.hook.ItemsAdderHook;
import fr.blocinfini.hook.VaultHook;
import fr.blocinfini.model.*;
import fr.blocinfini.util.Chat;
import fr.blocinfini.util.Text;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.TileState;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Cœur du jeu : casser le bloc, générer le suivant, phases, coffres, mobs, paliers, prestige. */
public final class Engine {
    private final BlocInfini plugin;
    public final NamespacedKey KEY_TABLE, KEY_MOB, KEY_GUARDIAN;
    private final Set<UUID> regenPending = new HashSet<>();

    public Engine(BlocInfini plugin) {
        this.plugin = plugin;
        KEY_TABLE = new NamespacedKey(plugin, "coffre");
        KEY_MOB = new NamespacedKey(plugin, "mob");
        KEY_GUARDIAN = new NamespacedKey(plugin, "gardien");
    }

    private ConfigurationSection cfg() { return plugin.getConfig(); }

    // ------------------------------------------------------------------ îles

    /**
     * Île du joueur, sans rien créer ni poser : utilisable partout (placeholders, autres fils).
     * null si le joueur n'a pas d'île ou si l'île n'a encore jamais eu de Bloc Infini.
     */
    public IslandData find(Player p) {
        UUID id = plugin.islands().islandOf(p);
        return id == null ? null : plugin.store().get(id);
    }

    /** Île du joueur (crée les données et le bloc si besoin). null si le joueur n'a pas d'île. */
    public IslandData islandOf(Player p, boolean create) {
        UUID id = plugin.islands().islandOf(p);
        if (id == null && create) id = plugin.islands().createFor(p);
        if (id == null) return null;
        IslandData d = plugin.store().getOrCreate(id);
        refreshMeta(d);
        ensureBlock(d);
        return d;
    }

    public void refreshMeta(IslandData d) {
        String n = plugin.islands().islandName(d.id);
        UUID o = plugin.islands().owner(d.id);
        if (n != null && !n.equals(d.name)) { d.name = n; d.dirty = true; }
        if (o != null && !o.equals(d.owner)) { d.owner = o; d.dirty = true; }
    }

    /** Place le bloc magique s'il n'existe pas encore. */
    public void ensureBlock(IslandData d) {
        if (d.hasBlock && d.blockLocation() != null) return;
        Location l = plugin.islands().defaultBlockLocation(d.id);
        if (l == null) return;
        plugin.store().moveBlock(d, l);
        generate(d, false);
        plugin.holograms().update(d);
    }

    public List<Player> onlineMembers(IslandData d) {
        List<Player> out = new ArrayList<>();
        for (UUID u : plugin.islands().members(d.id)) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) out.add(p);
        }
        return out;
    }

    public Phase phase(IslandData d) { return plugin.registry().phase(d.phase); }

    /** Change la phase d'une île (index et clé, pour retrouver la bonne phase si l'ordre change). */
    private void setPhaseIndex(IslandData d, int index) {
        int max = plugin.registry().phases.size() - 1;
        d.phase = Math.max(0, Math.min(max, index));
        if (!plugin.registry().fallback) d.phaseKey = plugin.registry().phase(d.phase).key;
        d.dirty = true;
    }

    public boolean isLastPhase(IslandData d) { return d.phase >= plugin.registry().phases.size() - 1; }

    // ------------------------------------------------------------------ multiplicateurs

    private double up(IslandData d, Upgrade.Effect e) {
        double v = 0;
        for (Upgrade u : plugin.registry().upgrades.values()) if (u.effect == e) v += u.value(d.upgrade(u.key));
        return v;
    }

    private double prestigeBonus(IslandData d, String key) {
        return d.prestige * cfg().getDouble("prestige.bonus-par-niveau." + key, 0);
    }

    public double moneyMultiplier(IslandData d) {
        return (1 + up(d, Upgrade.Effect.ARGENT) / 100.0 + prestigeBonus(d, "argent") / 100.0) * plugin.boosters().mult(Boosters.Type.ARGENT);
    }

    public double xpMultiplier(IslandData d) {
        return (1 + up(d, Upgrade.Effect.EXPERIENCE) / 100.0 + prestigeBonus(d, "experience") / 100.0) * plugin.boosters().mult(Boosters.Type.XP);
    }

    public double chestChance(IslandData d, Phase p) {
        if (p.chestTables.isEmpty()) return 0;
        return (p.chestChance + up(d, Upgrade.Effect.CHANCE_COFFRE) + prestigeBonus(d, "chance-coffre")) * plugin.boosters().mult(Boosters.Type.COFFRE);
    }

    public double doubleDropChance(IslandData d) {
        double c = up(d, Upgrade.Effect.DOUBLE_BUTIN) + prestigeBonus(d, "double-butin");
        if (plugin.boosters().mult(Boosters.Type.BUTIN) > 1) c = 100;
        return c;
    }

    public double mobChance(IslandData d, Phase p) {
        return p.mobChance * Math.max(0, 1 - up(d, Upgrade.Effect.CHANCE_MOB) / 100.0);
    }

    public boolean magnet(IslandData d) { return up(d, Upgrade.Effect.AIMANT) > 0; }

    public long blocksPerBreak() { return Math.max(1, Math.round(plugin.boosters().mult(Boosters.Type.BLOCS))); }

    private static boolean roll(double percent) { return percent > 0 && ThreadLocalRandom.current().nextDouble(100) < percent; }

    // ------------------------------------------------------------------ casser

    public void handleBreak(BlockBreakEvent e, IslandData d) {
        Player p = e.getPlayer();
        Block b = e.getBlock();
        if (d.guardianActive) {
            e.setCancelled(true);
            plugin.guardians().ensure(d);
            plugin.messages().actionBar(p, "gardien.bloque", "&c⚔ Le gardien protège le bloc ! Vaincs-le pour continuer.");
            return;
        }
        if (plugin.getConfig().getBoolean("securite.membres-seulement", true) && !p.hasPermission("blocinfini.admin")
                && !plugin.islands().members(d.id).contains(p.getUniqueId())) {
            e.setCancelled(true);
            plugin.messages().actionBar(p, "erreur.pas-membre", "&cCe bloc appartient à une autre île.");
            return;
        }
        Phase ph = phase(d);
        BlocInfiniBreakEvent api = new BlocInfiniBreakEvent(p, d.id, b, ph.key);
        Bukkit.getPluginManager().callEvent(api);
        if (api.isCancelled()) { e.setCancelled(true); return; }
        if (p.getGameMode() == GameMode.CREATIVE && cfg().getBoolean("securite.creatif-sans-recompense", true)) {
            // créatif : le bloc se régénère mais ne compte pas (pas d'argent, pas de progression)
            if (b.getState() instanceof Container c) c.getInventory().clear();
            e.setDropItems(false);
            e.setExpToDrop(0);
            plugin.messages().actionBar(p, "casse.creatif", "&7Mode créatif : ce bloc ne compte pas.");
            scheduleRegen(d);
            return;
        }
        boolean magnet = magnet(d);
        boolean custom = ItemsAdderHook.isCustomBlock(b); // ItemsAdder gère lui-même le butin de ses blocs
        boolean drops = true;
        // coffre généré : on vide le contenu nous-mêmes
        if (b.getState() instanceof Container c) {
            String table = (c instanceof TileState ts) ? ts.getPersistentDataContainer().get(KEY_TABLE, PersistentDataType.STRING) : null;
            Inventory inv = c.getInventory();
            List<ItemStack> content = new ArrayList<>();
            for (ItemStack it : inv.getContents()) if (it != null && !it.getType().isAir()) content.add(it.clone());
            inv.clear();
            deliver(p, b.getLocation(), content, magnet);
            if (table != null && !cfg().getBoolean("coffres.donner-le-conteneur", false)) {
                // le coffre lui-même n'est pas donné (sinon : coffres et boîtes de shulker gratuits)
                e.setDropItems(false);
                drops = false;
            }
            if (table != null) {
                d.chestsOpened++;
                plugin.quests().add(d, Quest.Type.OUVRIR_COFFRES, table, 1);
                plugin.quests().add(d, Quest.Type.OUVRIR_COFFRE, table, 1);
                LootTable lt = plugin.registry().loot.get(table);
                if (lt != null && lt.money > 0) {
                    double m = lt.money * moneyMultiplier(d);
                    VaultHook.deposit(p, m);
                    d.moneyEarned += m;
                }
            }
        }
        // butin
        int xp = cfg().getInt("recompenses.xp-par-bloc", 1);
        if (ph.xpPerBlock >= 0) xp = ph.xpPerBlock;
        int totalXp = (int) Math.round((e.getExpToDrop() + xp) * xpMultiplier(d));
        if (magnet && !custom) {
            if (drops) {
                List<ItemStack> list = new ArrayList<>(b.getDrops(p.getInventory().getItemInMainHand(), p));
                if (roll(doubleDropChance(d))) for (ItemStack it : new ArrayList<>(list)) list.add(it.clone());
                deliver(p, b.getLocation(), list, true);
            }
            e.setDropItems(false);
            e.setExpToDrop(0);
            if (totalXp > 0) p.giveExp(totalXp);
        } else {
            e.setExpToDrop(totalXp);
            if (drops) plugin.listeners().markDrop(b.getLocation(), !custom && roll(doubleDropChance(d)));
        }
        // argent
        double money = ph.moneyPerBlock >= 0 ? ph.moneyPerBlock : cfg().getDouble("recompenses.argent-par-bloc", 1.0);
        money *= moneyMultiplier(d);
        if (!VaultHook.ready()) money = 0;
        if (money > 0) {
            VaultHook.deposit(p, money);
            d.moneyEarned += money;
            plugin.quests().add(d, Quest.Type.GAGNER_ARGENT, "", Math.round(money));
        }
        // compteurs
        long add = blocksPerBreak();
        d.blocksInPhase += add;
        d.totalBlocks += add;
        d.contributions.merge(p.getUniqueId(), add, Long::sum);
        d.dirty = true;
        String typeName = b.getType().name();
        plugin.quests().add(d, Quest.Type.CASSER_BLOCS, typeName, add);
        plugin.quests().add(d, Quest.Type.CASSER_BLOC, typeName, add);
        if (cfg().getBoolean("affichage.barre-action", true)) {
            long req = ph.required;
            Object[] kv = {"%couleur%", ph.color, "%phase%", Text.strip(ph.name), "%blocs%", Text.num(Math.min(d.blocksInPhase, req)),
                    "%requis%", Text.num(req), "%barre%", Text.bar((double) d.blocksInPhase / req, 20, "&a", "&8"),
                    "%argent%", Text.num(money)};
            if (money > 0) plugin.messages().actionBar(p, "casse.barre-action", "%couleur%%phase% &8» &f%blocs%&7/&f%requis% %barre% &6+%argent%$", kv);
            else plugin.messages().actionBar(p, "casse.barre-action-sans-argent", "%couleur%%phase% &8» &f%blocs%&7/&f%requis% %barre%", kv);
        }
        checkMilestones(d, p);
        scheduleRegen(d);
    }

    /** Fait réapparaître le bloc après le délai réglé (une seule fois même si plusieurs casses arrivent). */
    private void scheduleRegen(IslandData d) {
        if (!regenPending.add(d.id)) return;
        long delay = Math.max(1, cfg().getLong("bloc.delai-regeneration-ticks", 1));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            regenPending.remove(d.id);
            if (plugin.store().get(d.id) == d) generate(d, true);
        }, delay);
    }

    /** Donne les objets au joueur (aimant) ou les fait jaillir du bloc. */
    public void deliver(Player p, Location at, List<ItemStack> items, boolean magnet) {
        Location spawn = at.clone().add(0.5, 1.1, 0.5);
        for (ItemStack it : items) {
            if (magnet) {
                for (ItemStack left : p.getInventory().addItem(it).values()) dropUp(spawn, left);
            } else dropUp(spawn, it);
        }
    }

    public void dropUp(Location l, ItemStack it) {
        Item ent = l.getWorld().dropItem(l, it);
        ent.setVelocity(new Vector(0, cfg().getDouble("bloc.force-jaillissement", 0.25), 0));
    }

    // ------------------------------------------------------------------ générer

    /** Génère le prochain bloc (ou le sceau du gardien). */
    public void generate(IslandData d, boolean effects) {
        Location l = d.blockLocation();
        if (l == null) return;
        Phase ph = phase(d);
        if (!d.guardianActive && d.blocksInPhase >= ph.required) {
            completePhase(d);
            return;
        }
        if (d.guardianActive) {
            setBlock(d, l, ph.sealBlock);
            pushUp(l);
            return;
        }
        Block b = l.getBlock();
        // coffre ?
        if (roll(chestChance(d, ph))) {
            String tableKey = ph.chestTables.pick();
            LootTable t = plugin.registry().loot.get(tableKey);
            if (t != null) {
                t = maybeUpgradeTable(d, t);
                placeChest(b, t, d);
                afterGenerate(d, ph, effects);
                return;
            }
        }
        // bloc
        String id;
        double special = up(d, Upgrade.Effect.BLOC_SPECIAL);
        if (!isLastPhase(d) && roll(special)) id = plugin.registry().phase(d.phase + 1).blocks.pick();
        else id = ph.blocks.pick();
        setBlock(d, l, id);
        // mob ?
        if (!ph.mobs.isEmpty() && roll(mobChance(d, ph))) {
            EntityType type = ph.mobs.pick();
            Bukkit.getScheduler().runTaskLater(plugin, () -> spawnMob(d, type), 10L);
        }
        afterGenerate(d, ph, effects);
    }

    /** Les joueurs (et mobs) coincés dans le bloc qui réapparaît sont remontés au-dessus. */
    private void pushUp(Location l) {
        org.bukkit.util.BoundingBox box = org.bukkit.util.BoundingBox.of(l.getBlock());
        for (Entity e : l.getWorld().getNearbyEntities(box.clone().expand(0.1))) {
            if (!(e instanceof LivingEntity) || !e.getBoundingBox().overlaps(box)) continue;
            Location to = e.getLocation().clone();
            to.setY(l.getBlockY() + 1.0);
            e.teleport(to);
            e.setFallDistance(0);
        }
    }

    private void afterGenerate(IslandData d, Phase ph, boolean effects) {
        Location bl = d.blockLocation();
        if (bl != null) pushUp(bl);
        plugin.holograms().update(d);
        if (!effects) return;
        Location l = d.blockLocation();
        if (l == null) return;
        if (cfg().getBoolean("effets.particules-regeneration", true)) {
            l.getWorld().spawnParticle(Particle.END_ROD, l.clone().add(0.5, 0.5, 0.5), 6, 0.35, 0.35, 0.35, 0.01);
        }
    }

    /** Pose un bloc (matériau ou itemsadder:pack:id) à l'emplacement du Bloc Infini de l'île. */
    public void setBlock(IslandData d, Location l, String id) {
        Block b = l.getBlock();
        if (ItemsAdderHook.isIa(id)) {
            if (ItemsAdderHook.place(id, l)) { support(d, b, false); return; }
            id = "STONE";
        }
        Material m = Material.matchMaterial(id);
        if (m == null || !m.isBlock()) m = Material.STONE;
        b.setType(m, false);
        support(d, b, m.hasGravity());
    }

    /**
     * Barrière invisible sous les blocs qui tombent (sable, gravier...) quand il n'y a rien dessous,
     * retirée dès que le bloc suivant n'en a plus besoin.
     */
    private void support(IslandData d, Block b, boolean gravity) {
        Block below = b.getRelative(0, -1, 0);
        if (gravity && cfg().getBoolean("bloc.support-anti-chute", true)) {
            if (below.getType().isAir()) {
                below.setType(Material.BARRIER, false);
                if (!d.supportBarrier) { d.supportBarrier = true; d.dirty = true; }
            }
        } else if (d.supportBarrier) {
            if (below.getType() == Material.BARRIER) below.setType(Material.AIR, false);
            d.supportBarrier = false;
            d.dirty = true;
        }
    }

    /** Retire la barrière de soutien de l'ancien emplacement (déplacement du bloc). */
    public void removeSupport(IslandData d, Location old) {
        if (!d.supportBarrier || old == null) return;
        Block below = old.getBlock().getRelative(0, -1, 0);
        if (below.getType() == Material.BARRIER) below.setType(Material.AIR, false);
        d.supportBarrier = false;
        d.dirty = true;
    }

    private LootTable maybeUpgradeTable(IslandData d, LootTable t) {
        if (!roll(up(d, Upgrade.Effect.COFFRE_RARE))) return t;
        LootTable best = null;
        for (LootTable o : plugin.registry().loot.values()) {
            if (o.rank > t.rank && (best == null || o.rank < best.rank)) best = o;
        }
        return best == null ? t : best;
    }

    public void placeChest(Block b, LootTable t, IslandData d) {
        Material cont = t.container.isBlock() ? t.container : Material.CHEST;
        b.setType(cont, false);
        support(d, b, false);
        if (b.getState() instanceof Container c) {
            if (c instanceof TileState ts) ts.getPersistentDataContainer().set(KEY_TABLE, PersistentDataType.STRING, t.key);
            c.setCustomName(Text.color(t.name));
            c.update(true, false);
        }
        if (b.getState() instanceof Container c2) fillInventory(c2.getInventory(), t);
        Location center = b.getLocation().add(0.5, 1, 0.5);
        if (t.particle != null) b.getWorld().spawnParticle(t.particle, center, 30, 0.4, 0.4, 0.4, 0.05);
        if (t.sound != null) b.getWorld().playSound(center, t.sound, 1f, 1f);
        if (t.announce) {
            plugin.messages().broadcast("coffre.annonce", "&f%ile% &7vient de trouver un %coffre% &7!",
                    "%ile%", d.name, "%coffre%", Text.color(t.name));
        }
    }

    public void fillInventory(Inventory inv, LootTable t) {
        int n = ThreadLocalRandom.current().nextInt(t.minItems, t.maxItems + 1);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) slots.add(i);
        Collections.shuffle(slots);
        int si = 0;
        for (int i = 0; i < n && si < slots.size(); i++) {
            ItemSpec s = t.items.pick();
            if (s == null) break;
            ItemStack it = s.create();
            if (it != null) inv.setItem(slots.get(si++), it);
        }
    }

    public List<ItemStack> rollLoot(LootTable t) {
        List<ItemStack> out = new ArrayList<>();
        int n = ThreadLocalRandom.current().nextInt(t.minItems, t.maxItems + 1);
        for (int i = 0; i < n; i++) {
            ItemSpec s = t.items.pick();
            if (s == null) break;
            ItemStack it = s.create();
            if (it != null) out.add(it);
        }
        return out;
    }

    private void spawnMob(IslandData d, EntityType type) {
        Location l = d.blockLocation();
        if (l == null || type.getEntityClass() == null) return;
        Location at = l.clone().add(0.5, 1, 0.5);
        int max = cfg().getInt("mobs.maximum-autour-du-bloc", 6);
        int near = 0;
        for (Entity e : at.getWorld().getNearbyEntities(at, 16, 16, 16)) {
            if (e instanceof LivingEntity && e.getPersistentDataContainer().has(KEY_MOB, PersistentDataType.STRING)) near++;
        }
        if (near >= max) return;
        at.getWorld().spawn(at, type.getEntityClass(), ent -> {
            ent.getPersistentDataContainer().set(KEY_MOB, PersistentDataType.STRING, d.id.toString());
            if (ent instanceof Ageable a && cfg().getBoolean("mobs.bebes-adultes", true)) a.setAdult();
        });
        at.getWorld().spawnParticle(Particle.CLOUD, at, 15, 0.3, 0.5, 0.3, 0.02);
    }

    // ------------------------------------------------------------------ phases

    private void completePhase(IslandData d) {
        Phase ph = phase(d);
        if (ph.guardian != null && cfg().getBoolean("gardiens.actif", true) && d.blockLocation() != null) {
            d.guardianActive = true;
            d.dirty = true;
            setBlock(d, d.blockLocation(), ph.sealBlock);
            pushUp(d.blockLocation());
            plugin.guardians().spawn(d, ph);
            plugin.holograms().update(d);
            return;
        }
        advancePhase(d);
    }

    /** Appelé quand la phase est finie (gardien vaincu ou pas de gardien). */
    public void advancePhase(IslandData d) {
        Phase old = phase(d);
        int oldIndex = d.phase;
        for (Player p : onlineMembers(d)) old.completeRewards.give(p, 1.0);
        if (!isLastPhase(d)) {
            setPhaseIndex(d, d.phase + 1);
            d.blocksInPhase = 0;
            Phase now = phase(d);
            announcePhase(d, now);
        } else {
            d.blocksInPhase = 0;
            d.cycles++;
            boolean first = !d.finished;
            d.finished = true;
            for (Player p : onlineMembers(d)) {
                plugin.messages().title(p, "titres.fin", "&6&l✦ BLOC MAÎTRISÉ ✦", "&eToutes les phases sont terminées ! &f/ob prestige");
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
            if (first) plugin.messages().broadcast("phase.fin-annonce", "&6✦ &f%ile% &ea terminé toutes les phases du Bloc Infini !", "%ile%", d.name);
        }
        d.dirty = true;
        plugin.quests().checkComputed(d);
        Bukkit.getPluginManager().callEvent(new PhaseChangeEvent(d.id, oldIndex, d.phase, false));
        applyBiome(d);
        firework(d);
        generate(d, true);
        plugin.dynmap().update(d);
    }

    private void announcePhase(IslandData d, Phase now) {
        for (Player p : onlineMembers(d)) {
            plugin.messages().title(p, "titres.phase", "%couleur%&l%phase%", "&7Phase %numero% / %total%",
                    "%couleur%", now.color, "%phase%", Text.strip(now.name), "%numero%", now.index + 1, "%total%", plugin.registry().phases.size());
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
            for (String line : now.enterMessage) p.sendMessage(Text.color(line));
        }
        if (cfg().getBoolean("phase.annonce-globale", true)) {
            plugin.messages().broadcast("phase.annonce", "&f%ile% &7atteint la phase %phase% &7!", "%ile%", d.name, "%phase%", Text.color(now.name));
        }
    }

    public void applyBiome(IslandData d) {
        Phase ph = phase(d);
        Location l = d.blockLocation();
        if (ph.biome == null || l == null || !cfg().getBoolean("biome.actif", true)) return;
        int r = cfg().getInt("biome.rayon", 16);
        World w = l.getWorld();
        for (int x = -r; x <= r; x += 4) for (int z = -r; z <= r; z += 4)
            for (int y = Math.max(w.getMinHeight(), l.getBlockY() - 32); y < Math.min(w.getMaxHeight(), l.getBlockY() + 48); y += 4)
                w.setBiome(l.getBlockX() + x, y, l.getBlockZ() + z, ph.biome);
        Set<Chunk> chunks = new HashSet<>();
        for (int x = -r; x <= r; x += 16) for (int z = -r; z <= r; z += 16) chunks.add(l.clone().add(x, 0, z).getChunk());
        for (Chunk c : chunks) w.refreshChunk(c.getX(), c.getZ());
    }

    public void firework(IslandData d) {
        Location l = d.blockLocation();
        if (l == null || !cfg().getBoolean("effets.feux-artifice", true)) return;
        Firework fw = l.getWorld().spawn(l.clone().add(0.5, 2, 0.5), Firework.class);
        FireworkMeta fm = fw.getFireworkMeta();
        fm.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.ORANGE, Color.YELLOW)
                .withFade(Color.WHITE).trail(true).flicker(true).build());
        fm.setPower(1);
        fw.setFireworkMeta(fm);
        fw.getPersistentDataContainer().set(KEY_MOB, PersistentDataType.STRING, "feu");
    }

    // ------------------------------------------------------------------ paliers

    private void checkMilestones(IslandData d, Player p) {
        ConfigurationSection s = cfg().getConfigurationSection("paliers");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            int n;
            try { n = Integer.parseInt(k); } catch (Exception ex) { continue; }
            if (d.totalBlocks < n || d.milestones.contains(n)) continue;
            d.milestones.add(n);
            d.dirty = true;
            Rewards r = Rewards.from(s.getConfigurationSection(k));
            r.give(p, 1.0);
            plugin.messages().broadcast("palier.annonce", "&f%ile% &7a cassé &e%n% &7blocs ! &8(&7récompense pour &f%joueur%&8)",
                    "%ile%", d.name, "%n%", Text.num(n), "%joueur%", p.getName());
            firework(d);
        }
    }

    // ------------------------------------------------------------------ prestige

    public double prestigeCost(IslandData d) {
        return cfg().getDouble("prestige.prix-de-base", 0) * Math.pow(cfg().getDouble("prestige.multiplicateur-prix", 1.5), d.prestige);
    }

    public boolean prestige(Player p, IslandData d) {
        if (!cfg().getBoolean("prestige.actif", true)) return false;
        if (!d.finished) { plugin.messages().send(p, "prestige.pas-fini", "&cTermine toutes les phases avant de faire un prestige."); return false; }
        if (d.guardianActive) { plugin.messages().send(p, "prestige.gardien", "&cVaincs d'abord le gardien en cours."); return false; }
        int max = cfg().getInt("prestige.maximum", 100);
        if (d.prestige >= max) { plugin.messages().send(p, "prestige.max", "&cTon île a atteint le prestige maximum."); return false; }
        if (!plugin.islands().isLeader(p, d.id) && !p.hasPermission("blocinfini.admin")) {
            plugin.messages().send(p, "prestige.chef", "&cSeul le chef de l'île peut faire un prestige."); return false;
        }
        double cost = prestigeCost(d);
        if (cost > 0 && !VaultHook.ready()) {
            plugin.messages().send(p, "prestige.economie", "&cAucune économie n'est disponible : le prestige payant est impossible.");
            return false;
        }
        if (cost > 0 && !VaultHook.has(p, cost)) {
            plugin.messages().send(p, "prestige.argent", "&cIl te faut &6%prix%$ &cpour faire un prestige.", "%prix%", Text.num(cost));
            return false;
        }
        PrestigeEvent ev = new PrestigeEvent(p, d.id, d.prestige + 1, cost);
        Bukkit.getPluginManager().callEvent(ev);
        if (ev.isCancelled()) return false;
        if (cost > 0 && !VaultHook.withdraw(p, cost)) {
            plugin.messages().send(p, "prestige.argent", "&cIl te faut &6%prix%$ &cpour faire un prestige.", "%prix%", Text.num(cost));
            return false;
        }
        int old = d.phase;
        d.prestige++;
        setPhaseIndex(d, 0);
        d.blocksInPhase = 0;
        d.finished = false;
        if (cfg().getBoolean("prestige.reinitialiser-quetes", true)) plugin.quests().resetStory(d);
        if (cfg().getBoolean("prestige.reinitialiser-ameliorations", false)) d.upgrades.clear();
        d.dirty = true;
        Rewards r = Rewards.from(cfg().getConfigurationSection("prestige.recompenses"));
        r.give(p, 1.0);
        for (String c : cfg().getStringList("prestige.commandes-par-membre")) {
            for (UUID m : plugin.islands().members(d.id)) {
                OfflinePlayer op = Bukkit.getOfflinePlayer(m);
                if (op.getName() != null) Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        c.replace("%joueur%", op.getName()).replace("%prestige%", String.valueOf(d.prestige)));
            }
        }
        for (Player m : onlineMembers(d)) {
            plugin.messages().title(m, "titres.prestige", "&d&l✦ PRESTIGE %prestige% ✦", "&7Ton île renaît, plus puissante !",
                    "%prestige%", Text.roman(d.prestige));
            m.playSound(m.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.5f);
        }
        plugin.messages().broadcast("prestige.annonce", "&d✦ &f%ile% &dpasse au prestige &f%prestige% &d!", "%ile%", d.name, "%prestige%", Text.roman(d.prestige));
        Bukkit.getPluginManager().callEvent(new PhaseChangeEvent(d.id, old, 0, true));
        plugin.quests().checkComputed(d);
        applyBiome(d);
        firework(d);
        generate(d, true);
        plugin.dynmap().update(d);
        return true;
    }

    // ------------------------------------------------------------------ améliorations

    public boolean buyUpgrade(Player p, IslandData d, Upgrade u) {
        int lvl = d.upgrade(u.key);
        if (lvl >= u.max()) { plugin.messages().send(p, "ameliorations.max", "&eCette amélioration est déjà au maximum."); return false; }
        Upgrade.Level next = u.levels.get(lvl);
        int phaseNum = d.finished || d.prestige > 0 ? Integer.MAX_VALUE : d.phase + 1;
        if (next.phaseRequired() > 0 && phaseNum < next.phaseRequired()) {
            plugin.messages().send(p, "ameliorations.phase", "&cIl faut atteindre la phase %phase%.", "%phase%", next.phaseRequired()); return false;
        }
        if (d.prestige < next.prestigeRequired()) {
            plugin.messages().send(p, "ameliorations.prestige", "&cIl faut le prestige %prestige%.", "%prestige%", next.prestigeRequired()); return false;
        }
        if (next.price() > 0 && !VaultHook.ready()) {
            plugin.messages().send(p, "ameliorations.economie", "&cAucune économie n'est disponible : les améliorations payantes sont désactivées."); return false;
        }
        if (!VaultHook.withdraw(p, next.price())) {
            plugin.messages().send(p, "ameliorations.argent", "&cIl te faut &6%prix%$&c.", "%prix%", Text.num(next.price())); return false;
        }
        d.upgrades.put(u.key, lvl + 1);
        d.dirty = true;
        plugin.messages().send(p, "ameliorations.achat", "&a%amelioration% &apasse au niveau &f%niveau%&a !", "%amelioration%", Text.color(u.name), "%niveau%", lvl + 1);
        p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 0.7f, 1.3f);
        return true;
    }

    // ------------------------------------------------------------------ admin

    public void setPhase(IslandData d, int index) {
        int old = d.phase;
        setPhaseIndex(d, index);
        d.blocksInPhase = 0;
        d.finished = false;
        plugin.guardians().remove(d);
        d.dirty = true;
        if (old != d.phase) Bukkit.getPluginManager().callEvent(new PhaseChangeEvent(d.id, old, d.phase, false));
        applyBiome(d);
        generate(d, true);
        plugin.dynmap().update(d);
    }

    /** Remet une île à zéro (commande admin). */
    public void reset(IslandData d) {
        plugin.guardians().remove(d);
        setPhaseIndex(d, 0);
        d.blocksInPhase = 0; d.totalBlocks = 0; d.prestige = 0; d.finished = false; d.cycles = 0;
        d.upgrades.clear(); d.questProgress.clear(); d.questsClaimed.clear(); d.milestones.clear();
        d.dailyProgress.clear(); d.dailyClaimed.clear(); d.contributions.clear();
        d.chestsOpened = 0; d.mobsKilled = 0; d.guardiansKilled = 0; d.moneyEarned = 0;
        d.dirty = true;
        applyBiome(d);
        generate(d, true);
        plugin.dynmap().update(d);
    }

    /** Vérifie que les blocs chargés existent (filet de sécurité contre les disparitions). */
    public void watchdog() {
        for (IslandData d : plugin.store().all()) {
            Location l = d.blockLocation();
            if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) continue;
            if (l.getBlock().getType().isAir() && !regenPending.contains(d.id)) generate(d, false);
        }
    }
}
