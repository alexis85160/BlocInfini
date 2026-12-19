package fr.blocinfini.listener;

import com.bgsoftware.superiorskyblock.api.events.IslandCreateEvent;
import com.bgsoftware.superiorskyblock.api.events.IslandDisbandEvent;
import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.UUID;

/** Crée le bloc à la création d'une île SuperiorSkyblock2, supprime la progression à sa dissolution. */
public final class SuperiorListener implements Listener {
    private final BlocInfini plugin;

    public SuperiorListener(BlocInfini plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreate(IslandCreateEvent e) {
        if (!plugin.getConfig().getBoolean("superiorskyblock.bloc-a-la-creation", true)) return;
        UUID id = e.getIsland().getUniqueId();
        long delay = plugin.getConfig().getLong("superiorskyblock.delai-creation-ticks", 60);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!plugin.islands().exists(id)) return;
            IslandData d = plugin.store().getOrCreate(id);
            plugin.engine().refreshMeta(d);
            plugin.engine().ensureBlock(d);
            plugin.engine().applyBiome(d);
        }, delay);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDisband(IslandDisbandEvent e) {
        if (!plugin.getConfig().getBoolean("superiorskyblock.supprimer-a-la-dissolution", true)) return;
        IslandData d = plugin.store().get(e.getIsland().getUniqueId());
        if (d == null) return;
        plugin.guardians().remove(d);
        plugin.holograms().remove(d);
        plugin.dynmap().remove(d);
        plugin.store().delete(d.id);
    }
}
