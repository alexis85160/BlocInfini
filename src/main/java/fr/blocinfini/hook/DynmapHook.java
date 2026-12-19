package fr.blocinfini.hook;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.model.Phase;
import fr.blocinfini.util.Log;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Set;

/**
 * Marqueurs Dynmap : un marqueur par Bloc Infini, avec sa phase et une fiche au clic.
 * Tout passe par réflexion : Dynmap n'est pas nécessaire pour compiler ni pour démarrer.
 */
public final class DynmapHook {
    private final BlocInfini plugin;
    private Object api, set;
    private Method getMarkerIcon, findMarker, createMarker, setLocation, setLabel, setDescription, deleteMarker;

    public DynmapHook(BlocInfini plugin) { this.plugin = plugin; }

    public boolean active() { return set != null; }

    public void init() {
        set = null;
        if (!plugin.getConfig().getBoolean("dynmap.actif", true)) return;
        Plugin dm = Bukkit.getPluginManager().getPlugin("dynmap");
        if (dm == null || !dm.isEnabled()) return;
        try {
            ClassLoader cl = dm.getClass().getClassLoader();
            Class<?> common = Class.forName("org.dynmap.DynmapCommonAPI", true, cl);
            Class<?> markerApi = Class.forName("org.dynmap.markers.MarkerAPI", true, cl);
            Class<?> markerSet = Class.forName("org.dynmap.markers.MarkerSet", true, cl);
            Class<?> marker = Class.forName("org.dynmap.markers.Marker", true, cl);
            Class<?> icon = Class.forName("org.dynmap.markers.MarkerIcon", true, cl);
            Class<?> description = Class.forName("org.dynmap.markers.MarkerDescription", true, cl);
            Class<?> generic = Class.forName("org.dynmap.markers.GenericMarker", true, cl);
            if (!common.isInstance(dm)) return;
            Object a = common.getMethod("getMarkerAPI").invoke(dm);
            if (a == null) return; // Dynmap pas encore prêt
            getMarkerIcon = markerApi.getMethod("getMarkerIcon", String.class);
            findMarker = markerSet.getMethod("findMarker", String.class);
            createMarker = markerSet.getMethod("createMarker", String.class, String.class, boolean.class, String.class,
                    double.class, double.class, double.class, icon, boolean.class);
            setLocation = marker.getMethod("setLocation", String.class, double.class, double.class, double.class);
            setLabel = generic.getMethod("setLabel", String.class);
            setDescription = description.getMethod("setDescription", String.class);
            deleteMarker = generic.getMethod("deleteMarker");

            String label = Text.strip(plugin.getConfig().getString("dynmap.calque", "Blocs Infinis"));
            Object ms = markerApi.getMethod("getMarkerSet", String.class).invoke(a, "blocinfini");
            if (ms == null) ms = markerApi.getMethod("createMarkerSet", String.class, String.class, Set.class, boolean.class)
                    .invoke(a, "blocinfini", label, null, false);
            else markerSet.getMethod("setMarkerSetLabel", String.class).invoke(ms, label);
            if (ms == null) return;
            markerSet.getMethod("setHideByDefault", boolean.class).invoke(ms, plugin.getConfig().getBoolean("dynmap.cache-par-defaut", false));
            api = a;
            set = ms;
            updateAll();
        } catch (Throwable t) {
            set = null;
            Log.warn("Dynmap : marqueurs indisponibles (" + t.getClass().getSimpleName() + " : " + t.getMessage() + ").");
        }
    }

    private static String html(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public void update(IslandData d) {
        if (set == null) return;
        try {
            Location l = d.blockLocation();
            String id = "ob_" + d.id;
            Object old = findMarker.invoke(set, id);
            if (l == null) { if (old != null) deleteMarker.invoke(old); return; }
            Phase ph = plugin.engine().phase(d);
            String label = Text.strip(Text.replace(plugin.getConfig().getString("dynmap.texte", "%ile% - %phase% (%blocs% blocs)"),
                    "%ile%", d.name, "%phase%", Text.strip(ph.name), "%blocs%", Text.num(d.totalBlocks), "%prestige%", d.prestige));
            String desc = "<div style=\"font-family:sans-serif\"><b>" + html(d.name) + "</b><br>"
                    + "Phase " + (ph.index + 1) + " : " + html(Text.strip(ph.name)) + "<br>"
                    + Text.num(d.blocksInPhase) + " / " + Text.num(ph.required) + " blocs<br>"
                    + "Total : " + Text.num(d.totalBlocks) + " blocs"
                    + (d.prestige > 0 ? "<br>Prestige " + Text.roman(d.prestige) : "")
                    + (d.guardianActive ? "<br><i>Combat de gardien en cours</i>" : "") + "</div>";
            String world = l.getWorld().getName();
            double x = l.getX() + 0.5, y = l.getY(), z = l.getZ() + 0.5;
            Object m = old;
            if (m != null) {
                setLocation.invoke(m, world, x, y, z);
                setLabel.invoke(m, label);
            } else {
                Object icon = getMarkerIcon.invoke(api, plugin.getConfig().getString("dynmap.icone", "star"));
                if (icon == null) icon = getMarkerIcon.invoke(api, "default");
                m = createMarker.invoke(set, id, label, false, world, x, y, z, icon, false);
            }
            if (m != null) setDescription.invoke(m, desc);
        } catch (Throwable t) {
            Log.warnOnce("dynmap-update", 600_000, "Dynmap : mise à jour d'un marqueur impossible (" + t.getMessage() + ").");
        }
    }

    public void remove(IslandData d) {
        if (set == null) return;
        try {
            Object m = findMarker.invoke(set, "ob_" + d.id);
            if (m != null) deleteMarker.invoke(m);
        } catch (Throwable ignored) {}
    }

    public void updateAll() { for (IslandData d : plugin.store().all()) update(d); }
}
