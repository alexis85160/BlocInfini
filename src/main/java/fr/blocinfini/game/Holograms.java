package fr.blocinfini.game;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.model.Phase;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Hologramme (TextDisplay) au-dessus de chaque bloc magique. Non sauvegardé : recréé quand un joueur approche. */
public final class Holograms {
    private final BlocInfini plugin;
    private final Map<UUID, UUID> displays = new HashMap<>();

    public Holograms(BlocInfini plugin) { this.plugin = plugin; }

    private boolean enabled() { return plugin.getConfig().getBoolean("hologramme.actif", true); }

    private TextDisplay get(IslandData d) {
        UUID u = displays.get(d.id);
        if (u == null) return null;
        Entity e = Bukkit.getEntity(u);
        return e instanceof TextDisplay td && td.isValid() ? td : null;
    }

    public String text(IslandData d) {
        Phase ph = plugin.engine().phase(d);
        List<String> lines;
        if (d.guardianActive && ph.guardian != null) {
            lines = plugin.messages().list("hologramme.gardien", List.of("&c&l⚔ GARDIEN ⚔", "%gardien%", "&7Vaincs-le pour continuer"),
                    "%gardien%", ph.guardian.name);
        } else {
            lines = plugin.messages().list("hologramme.lignes", List.of(
                    "&6&l✦ BLOC INFINI ✦",
                    "%couleur%%phase% &8(&7%numero%/%total%&8)",
                    "%barre% &f%pourcent%",
                    "&7%blocs% / %requis% blocs",
                    "%prestige%"),
                    "%couleur%", ph.color, "%phase%", Text.strip(ph.name), "%numero%", ph.index + 1,
                    "%total%", plugin.registry().phases.size(),
                    "%barre%", Text.bar((double) d.blocksInPhase / ph.required, 20, "&a", "&8"),
                    "%pourcent%", Text.percent((double) d.blocksInPhase / ph.required),
                    "%blocs%", Text.num(d.blocksInPhase), "%requis%", Text.num(ph.required),
                    "%prestige%", d.prestige > 0 ? Text.color("&d✦ Prestige " + Text.roman(d.prestige)) : "");
        }
        StringBuilder sb = new StringBuilder();
        for (String s : lines) {
            if (Text.strip(s).isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(Text.color(s));
        }
        return sb.toString();
    }

    public void update(IslandData d) {
        if (!enabled()) return;
        TextDisplay td = get(d);
        if (td != null) td.setText(text(d));
    }

    private void spawn(IslandData d, Location l) {
        Location at = l.clone().add(0.5, plugin.getConfig().getDouble("hologramme.hauteur", 2.6), 0.5);
        TextDisplay td = at.getWorld().spawn(at, TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setSeeThrough(false);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(90, 0, 0, 0));
            t.setViewRange((float) plugin.getConfig().getDouble("hologramme.distance", 0.5));
            t.getPersistentDataContainer().set(plugin.engine().KEY_MOB, PersistentDataType.STRING, "hologramme");
            t.setText(text(d));
        });
        displays.put(d.id, td.getUniqueId());
    }

    /** Toutes les 2 s : crée les hologrammes près des joueurs, supprime ceux qui ne servent plus. */
    public void tick() {
        if (!enabled()) { removeAll(); return; }
        double range = plugin.getConfig().getDouble("hologramme.rayon-apparition", 48);
        double height = plugin.getConfig().getDouble("hologramme.hauteur", 2.6);
        // îles à afficher : celles où se trouve au moins un joueur, assez près du bloc
        Set<UUID> wanted = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = plugin.islands().islandAt(p.getLocation());
            if (id == null || wanted.contains(id)) continue;
            IslandData d = plugin.store().get(id);
            Location l = d == null ? null : d.blockLocation();
            if (l == null || !l.getWorld().equals(p.getWorld()) || l.distanceSquared(p.getLocation()) > range * range) continue;
            wanted.add(id);
        }
        for (Iterator<Map.Entry<UUID, UUID>> it = displays.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, UUID> en = it.next();
            if (wanted.contains(en.getKey())) continue;
            Entity e = Bukkit.getEntity(en.getValue());
            if (e != null) e.remove();
            it.remove();
        }
        for (UUID id : wanted) {
            IslandData d = plugin.store().get(id);
            Location l = d.blockLocation();
            if (l == null || !l.isChunkLoaded()) continue;
            TextDisplay td = get(d);
            if (td == null) { spawn(d, l); continue; }
            Location want = l.clone().add(0.5, height, 0.5);
            if (td.getLocation().distanceSquared(want) > 0.25) td.teleport(want);
        }
    }

    /** Retire l'hologramme d'une île (il revient tout seul au prochain passage). */
    public void remove(IslandData d) {
        UUID u = displays.remove(d.id);
        if (u == null) return;
        Entity e = Bukkit.getEntity(u);
        if (e != null) e.remove();
    }

    public void removeAll() {
        for (UUID u : displays.values()) {
            Entity e = Bukkit.getEntity(u);
            if (e != null) e.remove();
        }
        displays.clear();
    }
}
