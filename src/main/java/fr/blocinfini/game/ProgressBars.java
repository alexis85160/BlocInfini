package fr.blocinfini.game;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.model.Phase;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Barre de boss de progression, visible quand le joueur est près d'un bloc magique. */
public final class ProgressBars {
    private final BlocInfini plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    public final NamespacedKey KEY_OFF;

    public ProgressBars(BlocInfini plugin) {
        this.plugin = plugin;
        KEY_OFF = new NamespacedKey(plugin, "barre-off");
    }

    public boolean disabledFor(Player p) {
        return p.getPersistentDataContainer().has(KEY_OFF, PersistentDataType.BYTE);
    }

    public void toggle(Player p) {
        if (disabledFor(p)) p.getPersistentDataContainer().remove(KEY_OFF);
        else p.getPersistentDataContainer().set(KEY_OFF, PersistentDataType.BYTE, (byte) 1);
        tick();
    }

    public void remove(Player p) {
        BossBar b = bars.remove(p.getUniqueId());
        if (b != null) b.removeAll();
    }

    public void removeAll() {
        for (BossBar b : bars.values()) b.removeAll();
        bars.clear();
    }

    /** Le Bloc Infini de l'île où se trouve le joueur, s'il est assez proche. */
    private IslandData nearby(Player p, double radius) {
        UUID id = plugin.islands().islandAt(p.getLocation());
        IslandData d = id == null ? null : plugin.store().get(id);
        if (d == null) return null;
        Location l = d.blockLocation();
        if (l == null || !l.getWorld().equals(p.getWorld()) || l.distanceSquared(p.getLocation()) > radius * radius) return null;
        return d;
    }

    public void tick() {
        if (!plugin.getConfig().getBoolean("barre-progression.actif", true)) { removeAll(); return; }
        double r = plugin.getConfig().getDouble("barre-progression.rayon", 40);
        for (Player p : Bukkit.getOnlinePlayers()) {
            IslandData best = disabledFor(p) ? null : nearby(p, r);
            if (best == null || best.guardianActive) { remove(p); continue; }
            Phase ph = plugin.engine().phase(best);
            BossBar bar = bars.computeIfAbsent(p.getUniqueId(), k -> {
                BossBar b = Bukkit.createBossBar("", BarColor.GREEN, BarStyle.SEGMENTED_20);
                b.addPlayer(p);
                return b;
            });
            bar.setProgress(Math.max(0, Math.min(1, (double) best.blocksInPhase / ph.required)));
            BarColor color;
            try { color = BarColor.valueOf(plugin.getConfig().getString("barre-progression.couleurs." + ph.key, "GREEN").toUpperCase(Locale.ROOT)); }
            catch (Exception e) { color = BarColor.GREEN; }
            bar.setColor(color);
            bar.setTitle(plugin.messages().get("barre-progression.titre",
                    "%couleur%%phase% &8» &f%blocs%&7/&f%requis% &8(&e%pourcent%&8)%prestige%",
                    "%couleur%", ph.color, "%phase%", Text.strip(ph.name), "%blocs%", Text.num(best.blocksInPhase),
                    "%requis%", Text.num(ph.required), "%pourcent%", Text.percent((double) best.blocksInPhase / ph.required),
                    "%prestige%", best.prestige > 0 ? " &d✦" + Text.roman(best.prestige) : "", "%ile%", best.name));
        }
        for (UUID u : new ArrayList<>(bars.keySet())) if (Bukkit.getPlayer(u) == null) { bars.remove(u).removeAll(); }
    }
}
