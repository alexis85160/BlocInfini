package fr.blocinfini.game;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.api.GuardianDefeatEvent;
import fr.blocinfini.api.GuardianSpawnEvent;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.model.Guardian;
import fr.blocinfini.model.LootTable;
import fr.blocinfini.model.Phase;
import fr.blocinfini.model.Quest;
import fr.blocinfini.util.ItemBuilder;
import fr.blocinfini.util.Text;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Gardiens de phase : un boss apparaît à la fin de chaque phase et scelle le bloc jusqu'à sa mort. */
public final class Guardians {
    private final BlocInfini plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Long> lastMinion = new HashMap<>();

    public Guardians(BlocInfini plugin) { this.plugin = plugin; }

    private LivingEntity entity(IslandData d) {
        if (d.guardianEntity == null) return null;
        Entity e = Bukkit.getEntity(d.guardianEntity);
        return e instanceof LivingEntity le && le.isValid() && !le.isDead() ? le : null;
    }

    public void spawn(IslandData d, Phase ph) {
        Location l = d.blockLocation();
        Guardian g = ph.guardian;
        if (l == null || g == null || g.type.getEntityClass() == null) return;
        Location at = l.clone().add(0.5, 1.2, 0.5);
        Entity raw = at.getWorld().spawn(at, g.type.getEntityClass(), e -> {
            e.getPersistentDataContainer().set(plugin.engine().KEY_GUARDIAN, PersistentDataType.STRING, d.id.toString());
            e.setCustomName(Text.color(g.name));
            e.setCustomNameVisible(true);
            e.setPersistent(true);
            if (e instanceof LivingEntity le) {
                le.setRemoveWhenFarAway(false);
                attr(le, Attribute.GENERIC_MAX_HEALTH, g.health);
                le.setHealth(Math.max(1, g.health));
                if (g.damage > 0) attr(le, Attribute.GENERIC_ATTACK_DAMAGE, g.damage);
                if (g.speed > 0) attr(le, Attribute.GENERIC_MOVEMENT_SPEED, g.speed);
                if (g.armor > 0) attr(le, Attribute.GENERIC_ARMOR, g.armor);
                attr(le, Attribute.GENERIC_KNOCKBACK_RESISTANCE, 0.6);
                EntityEquipment eq = le.getEquipment();
                if (eq != null) for (Map.Entry<EquipmentSlot, String> en : g.equipment.entrySet()) {
                    eq.setItem(en.getKey(), new ItemStack(ItemBuilder.mat(en.getValue(), Material.AIR)));
                    eq.setDropChance(en.getKey(), 0f);
                }
                for (PotionEffect pe : g.effects) le.addPotionEffect(pe);
            }
            if (e instanceof Ageable a) a.setAdult();
            if (e instanceof Slime s) s.setSize(4);
        });
        d.guardianEntity = raw.getUniqueId();
        d.dirty = true;
        if (raw instanceof LivingEntity le) Bukkit.getPluginManager().callEvent(new GuardianSpawnEvent(d.id, ph.key, le));
        at.getWorld().strikeLightningEffect(at);
        at.getWorld().spawnParticle(Particle.EXPLOSION, at, 3, 0.5, 0.5, 0.5, 0);
        for (Player p : plugin.engine().onlineMembers(d)) {
            plugin.messages().title(p, "titres.gardien", "&c&l⚔ GARDIEN ⚔", "%nom% &7protège la phase !", "%nom%", Text.color(g.name));
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.2f);
        }
        bar(d, g);
    }

    private static void attr(LivingEntity le, Attribute a, double v) {
        AttributeInstance ai = le.getAttribute(a);
        if (ai != null) ai.setBaseValue(v);
    }

    private BossBar bar(IslandData d, Guardian g) {
        return bars.computeIfAbsent(d.id, k -> {
            BarColor c;
            try { c = BarColor.valueOf(g.barColor.toUpperCase(Locale.ROOT)); } catch (Exception e) { c = BarColor.RED; }
            return Bukkit.createBossBar(Text.color(g.name), c, BarStyle.SEGMENTED_10);
        });
    }

    /**
     * Les entités autour du bloc sont-elles chargées ? (Paper les charge après les chunks :
     * sans cette vérification, on ferait apparaître un deuxième gardien.)
     */
    private boolean entitiesLoaded(Location l) {
        World w = l.getWorld();
        int r = (int) Math.ceil((plugin.getConfig().getDouble("gardiens.distance-max", 20) + 8) / 16.0);
        int cx = l.getBlockX() >> 4, cz = l.getBlockZ() >> 4;
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
            if (!w.isChunkLoaded(x, z) || !w.getChunkAt(x, z).isEntitiesLoaded()) return false;
        }
        return true;
    }

    /** Si le gardien a disparu (chunk, bug...), on le refait apparaître. */
    public void ensure(IslandData d) {
        if (!d.guardianActive) return;
        if (entity(d) != null) return;
        Location l = d.blockLocation();
        if (l == null || !l.isChunkLoaded() || !entitiesLoaded(l)) return;
        // cherche un gardien existant autour (après redémarrage, l'UUID reste le même)
        for (Entity e : l.getWorld().getNearbyEntities(l, 48, 64, 48)) {
            String tag = e.getPersistentDataContainer().get(plugin.engine().KEY_GUARDIAN, PersistentDataType.STRING);
            if (d.id.toString().equals(tag) && e.isValid()) { d.guardianEntity = e.getUniqueId(); return; }
        }
        Phase ph = plugin.engine().phase(d);
        if (ph.guardian == null) { d.guardianActive = false; plugin.engine().advancePhase(d); return; }
        spawn(d, ph);
    }

    public void remove(IslandData d) {
        LivingEntity le = entity(d);
        if (le != null) le.remove();
        d.guardianActive = false;
        d.guardianEntity = null;
        d.dirty = true;
        lastMinion.remove(d.id);
        BossBar b = bars.remove(d.id);
        if (b != null) b.removeAll();
    }

    /** Un gardien d'une île qui n'en attend pas (ancien, en double) : on le retire sans récompense. */
    public boolean isStale(Entity e) {
        String tag = e.getPersistentDataContainer().get(plugin.engine().KEY_GUARDIAN, PersistentDataType.STRING);
        if (tag == null) return false;
        IslandData d;
        try { d = plugin.store().get(UUID.fromString(tag)); } catch (IllegalArgumentException ex) { return true; }
        if (d == null || !d.guardianActive) return true;
        return d.guardianEntity != null && !d.guardianEntity.equals(e.getUniqueId()) && entity(d) != null;
    }

    public void removeAllBars() {
        for (BossBar b : bars.values()) b.removeAll();
        bars.clear();
    }

    /** Mort d'un gardien. */
    public void onDeath(LivingEntity ent, Player killer) {
        String tag = ent.getPersistentDataContainer().get(plugin.engine().KEY_GUARDIAN, PersistentDataType.STRING);
        if (tag == null) return;
        IslandData d;
        try { d = plugin.store().get(UUID.fromString(tag)); } catch (IllegalArgumentException e) { return; }
        if (d == null || !d.guardianActive) return;
        // seul le gardien en cours compte (un ancien gardien resté dans un chunk ne donne rien)
        if (d.guardianEntity != null && !d.guardianEntity.equals(ent.getUniqueId())) return;
        Phase ph = plugin.engine().phase(d);
        Guardian g = ph.guardian;
        d.guardianActive = false;
        d.guardianEntity = null;
        d.guardiansKilled++;
        d.dirty = true;
        lastMinion.remove(d.id);
        BossBar b = bars.remove(d.id);
        if (b != null) b.removeAll();
        Player receiver = killer;
        if (receiver == null) {
            List<Player> m = plugin.engine().onlineMembers(d);
            if (!m.isEmpty()) receiver = m.get(0);
        }
        if (g != null && receiver != null) {
            g.rewards.give(receiver, plugin.engine().moneyMultiplier(d));
            if (g.chest != null) {
                LootTable t = plugin.registry().loot.get(g.chest);
                if (t != null) plugin.engine().deliver(receiver, receiver.getLocation(), plugin.engine().rollLoot(t), true);
            }
        }
        plugin.quests().add(d, Quest.Type.VAINCRE_GARDIENS, ph.key, 1);
        Bukkit.getPluginManager().callEvent(new GuardianDefeatEvent(d.id, ph.key, killer));
        if (g != null) plugin.messages().broadcast("gardien.vaincu", "&f%ile% &7a vaincu %nom% &7!", "%ile%", d.name, "%nom%", Text.color(g.name));
        plugin.engine().advancePhase(d);
    }

    /** Chaque seconde : barre de vie, laisse (le gardien reste près du bloc), renforts. */
    public void tick() {
        for (IslandData d : plugin.store().all()) {
            if (!d.guardianActive) continue;
            Location l = d.blockLocation();
            if (l == null || !l.isChunkLoaded()) continue;
            LivingEntity le = entity(d);
            Phase ph = plugin.engine().phase(d);
            if (le == null) {
                // personne autour ? on attend qu'un joueur revienne
                boolean someone = false;
                for (Player p : l.getWorld().getPlayers()) if (p.getLocation().distanceSquared(l) < 48 * 48) { someone = true; break; }
                if (someone) ensure(d);
                continue;
            }
            Location center = l.clone().add(0.5, 1, 0.5);
            double leash = plugin.getConfig().getDouble("gardiens.distance-max", 20);
            if (!le.getWorld().equals(l.getWorld()) || le.getLocation().distanceSquared(center) > leash * leash
                    || le.getLocation().getY() < l.getY() - 6) {
                le.teleport(center);
                le.setFallDistance(0);
            }
            if (ph.guardian == null) continue;
            BossBar bar = bar(d, ph.guardian);
            AttributeInstance max = le.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            double m = max == null ? 20 : max.getValue();
            bar.setProgress(Math.max(0, Math.min(1, le.getHealth() / m)));
            bar.setTitle(Text.color(ph.guardian.name + " &8» &c" + Text.num(Math.ceil(le.getHealth())) + " ❤"));
            Set<Player> near = new HashSet<>();
            for (Player p : l.getWorld().getPlayers()) if (p.getLocation().distanceSquared(l) < 40 * 40) near.add(p);
            for (Player p : new ArrayList<>(bar.getPlayers())) if (!near.contains(p)) bar.removePlayer(p);
            for (Player p : near) bar.addPlayer(p);
            // cible le joueur le plus proche
            if (le instanceof Mob mob && (mob.getTarget() == null || !mob.getTarget().isValid())) {
                Player best = null; double bd = Double.MAX_VALUE;
                for (Player p : near) {
                    if (p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) continue;
                    double dd = p.getLocation().distanceSquared(le.getLocation());
                    if (dd < bd) { bd = dd; best = p; }
                }
                if (best != null) mob.setTarget(best);
            }
            // renforts
            Guardian g = ph.guardian;
            if (!g.minions.isEmpty() && !near.isEmpty()) {
                long now = System.currentTimeMillis();
                long last = lastMinion.getOrDefault(d.id, now);
                if (!lastMinion.containsKey(d.id)) lastMinion.put(d.id, now);
                else if (now - last >= g.minionEverySeconds * 1000L) {
                    lastMinion.put(d.id, now);
                    EntityType t = g.minions.get(ThreadLocalRandom.current().nextInt(g.minions.size()));
                    if (t.getEntityClass() != null) {
                        Location at = le.getLocation().add(ThreadLocalRandom.current().nextDouble(-2, 2), 0.5, ThreadLocalRandom.current().nextDouble(-2, 2));
                        le.getWorld().spawn(at, t.getEntityClass(), e -> e.getPersistentDataContainer()
                                .set(plugin.engine().KEY_MOB, PersistentDataType.STRING, d.id.toString()));
                        le.getWorld().spawnParticle(Particle.WITCH, at, 20, 0.3, 0.5, 0.3, 0);
                    }
                }
            }
        }
    }
}
