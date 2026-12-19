package fr.blocinfini.hook;

import fr.blocinfini.util.Log;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * ItemsAdder par réflexion : aucun besoin de l'avoir pour compiler ou démarrer.
 * Les identifiants s'écrivent "itemsadder:pack:id" dans les fichiers de config.
 */
public final class ItemsAdderHook {
    private static final String PREFIX = "itemsadder:";
    private static Method stackGetInstance, stackGetItem, stackInRegistry, blockPlace, blockByPlaced, blockInRegistry;
    private static volatile boolean ready, dataLoaded, listening;

    private ItemsAdderHook() {}

    public static void init() {
        ready = false;
        Plugin ia = Bukkit.getPluginManager().getPlugin("ItemsAdder");
        if (ia == null || !ia.isEnabled()) return;
        try {
            Class<?> cs = Class.forName("dev.lone.itemsadder.api.CustomStack");
            stackGetInstance = cs.getMethod("getInstance", String.class);
            stackGetItem = cs.getMethod("getItemStack");
            stackInRegistry = cs.getMethod("isInRegistry", String.class);
            Class<?> cb = Class.forName("dev.lone.itemsadder.api.CustomBlock");
            blockPlace = cb.getMethod("place", String.class, Location.class);
            blockByPlaced = cb.getMethod("byAlreadyPlaced", Block.class);
            blockInRegistry = cb.getMethod("isInRegistry", String.class);
            ready = true;
        } catch (Throwable t) {
            Log.warnOnce("ia-api", 600_000, "API ItemsAdder inutilisable (" + t.getClass().getSimpleName() + " : " + t.getMessage() + ").");
        }
    }

    /**
     * Prévient le plugin quand ItemsAdder a fini de charger ses objets (au démarrage puis à chaque /iazip),
     * pour vérifier les identifiants itemsadder: des phases et des coffres.
     */
    @SuppressWarnings("unchecked")
    public static void listen(Plugin owner, Runnable onData) {
        if (listening || !ready) return;
        try {
            Class<? extends Event> c = (Class<? extends Event>) Class.forName("dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent");
            Bukkit.getPluginManager().registerEvent(c, new Listener() {}, EventPriority.MONITOR, (l, e) -> {
                if (!c.isInstance(e)) return;
                dataLoaded = true;
                onData.run();
            }, owner);
            listening = true;
        } catch (Throwable t) {
            Log.warn("Impossible d'écouter le chargement d'ItemsAdder : " + t.getMessage());
        }
    }

    public static boolean ready() { return ready; }

    /** ItemsAdder a fini de charger ses objets : on peut vérifier les identifiants. */
    public static boolean dataLoaded() { return ready && dataLoaded; }

    /** État pour le rapport de démarrage et /oba version. */
    public static String status() {
        Plugin ia = Bukkit.getPluginManager().getPlugin("ItemsAdder");
        if (ia == null) return "absent";
        if (!ia.isEnabled()) return "installé mais désactivé (erreur au démarrage d'ItemsAdder, voir son journal)";
        if (!ready) return "API inutilisable";
        return dataLoaded ? "actif" : "actif, chargement des objets en cours";
    }

    public static boolean isIa(String id) {
        return id != null && id.toLowerCase(Locale.ROOT).startsWith(PREFIX);
    }

    public static String strip(String id) { return id.substring(PREFIX.length()); }

    /** Le bloc ou l'objet existe-t-il dans ItemsAdder ? (vrai tant que les données ne sont pas chargées) */
    public static boolean exists(String id) {
        if (!dataLoaded()) return true;
        try {
            String s = strip(id);
            return (boolean) blockInRegistry.invoke(null, s) || (boolean) stackInRegistry.invoke(null, s);
        } catch (Throwable t) { return true; }
    }

    public static boolean isBlock(String id) {
        if (!dataLoaded()) return true;
        try { return (boolean) blockInRegistry.invoke(null, strip(id)); }
        catch (Throwable t) { return true; }
    }

    public static ItemStack item(String id) {
        if (!ready) return null;
        try {
            Object o = stackGetInstance.invoke(null, strip(id));
            if (o == null) return null;
            return ((ItemStack) stackGetItem.invoke(o)).clone();
        } catch (Throwable t) { return null; }
    }

    public static boolean place(String id, Location loc) {
        if (!ready) return false;
        try {
            Object o = blockPlace.invoke(null, strip(id), loc);
            return o != null;
        } catch (Throwable t) { return false; }
    }

    /** Ce bloc posé dans le monde est-il un bloc ItemsAdder ? */
    public static boolean isCustomBlock(Block b) {
        if (!ready) return false;
        try { return blockByPlaced.invoke(null, b) != null; }
        catch (Throwable t) { return false; }
    }
}
