package fr.blocinfini.listener;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.gui.Menu;
import fr.blocinfini.model.Quest;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.block.BlockState;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class GameListener implements Listener {
    private final BlocInfini plugin;
    /** blocs cassés à ce tick : clé -> doubler le butin ? */
    private final Map<String, Boolean> pendingDrops = new HashMap<>();

    public GameListener(BlocInfini plugin) { this.plugin = plugin; }

    public void markDrop(Location l, boolean doubled) { pendingDrops.put(IslandData.key(l), doubled); }

    // ------------------------------------------------------------- bloc magique
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        IslandData d = plugin.store().atBlock(e.getBlock().getLocation());
        if (d != null) plugin.engine().handleBreak(e, d);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent e) {
        Boolean doubled = pendingDrops.remove(IslandData.key(e.getBlock().getLocation()));
        if (doubled == null) return;
        double force = plugin.getConfig().getDouble("bloc.force-jaillissement", 0.25);
        for (Item it : e.getItems()) {
            if (doubled) {
                ItemStack s = it.getItemStack();
                s.setAmount(Math.min(s.getMaxStackSize(), s.getAmount() * 2));
                it.setItemStack(s);
            }
            Location l = e.getBlock().getLocation().add(0.5, 1.1, 0.5);
            it.teleport(l);
            it.setVelocity(new Vector(0, force, 0));
        }
    }

    // ------------------------------------------------------------- protection du bloc
    private boolean isMagic(Block b) { return plugin.store().atBlock(b.getLocation()) != null; }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(this::isMagic); }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(this::isMagic); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (isMagic(b)) { e.setCancelled(true); return; } }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (isMagic(b)) { e.setCancelled(true); return; } }

    /** Aucune entité (enderman, wither, ravageur, mouton, bloc qui tombe...) ne peut modifier le bloc. */
    @EventHandler(ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        if (!(e.getEntity() instanceof Player) && isMagic(e.getBlock())) e.setCancelled(true);
    }

    /** L'eau et la lave ne l'emportent pas, l'œuf de dragon ne se téléporte pas. */
    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (isMagic(e.getToBlock()) || isMagic(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) { if (isMagic(e.getBlock())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onForm(BlockFormEvent e) { if (isMagic(e.getBlock())) e.setCancelled(true); }

    /** Pas de neige poudreuse (ou autre) récupérée au seau : le bloc se casse normalement. */
    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketFillEvent e) {
        if (isMagic(e.getBlockClicked()) || isMagic(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) { if (isMagic(e.getBlock())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) { if (isMagic(e.getBlock())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) { if (isMagic(e.getBlock())) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onPlaceOnMagic(BlockPlaceEvent e) {
        // rien ne se pose à l'emplacement du bloc (même pendant le court instant où il réapparaît)
        if (isMagic(e.getBlockPlaced())) { e.setCancelled(true); return; }
        if (e instanceof BlockMultiPlaceEvent m) {
            for (BlockState st : m.getReplacedBlockStates()) if (isMagic(st.getBlock())) { e.setCancelled(true); return; }
        }
    }

    // ------------------------------------------------------------- mobs & gardiens
    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        LivingEntity ent = e.getEntity();
        Player killer = ent.getKiller();
        if (ent.getPersistentDataContainer().has(plugin.engine().KEY_GUARDIAN, PersistentDataType.STRING)) {
            e.getDrops().clear();
            plugin.guardians().onDeath(ent, killer);
            return;
        }
        String tag = ent.getPersistentDataContainer().get(plugin.engine().KEY_MOB, PersistentDataType.STRING);
        if (tag == null || killer == null) return;
        try {
            IslandData d = plugin.store().get(UUID.fromString(tag));
            if (d == null) return;
            d.mobsKilled++;
            d.dirty = true;
            plugin.quests().add(d, Quest.Type.TUER_MOBS, ent.getType().name(), 1);
            plugin.quests().add(d, Quest.Type.TUER_MOB, ent.getType().name(), 1);
            e.setDroppedExp((int) Math.round(e.getDroppedExp() * plugin.engine().xpMultiplier(d)));
        } catch (IllegalArgumentException ignored) {}
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuardianTransform(EntityTransformEvent e) {
        if (e.getEntity().getPersistentDataContainer().has(plugin.engine().KEY_GUARDIAN, PersistentDataType.STRING)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuardianCombust(EntityCombustEvent e) {
        if (!(e instanceof EntityCombustByEntityEvent) && !(e instanceof EntityCombustByBlockEvent)
                && e.getEntity().getPersistentDataContainer().has(plugin.engine().KEY_GUARDIAN, PersistentDataType.STRING)) e.setCancelled(true);
    }

    /** Entités chargées avec un chunk : hologrammes orphelins et anciens gardiens en double. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (en instanceof TextDisplay td && "hologramme".equals(td.getPersistentDataContainer().get(plugin.engine().KEY_MOB, PersistentDataType.STRING))) {
                td.remove();
            } else if (en instanceof LivingEntity && plugin.guardians().isStale(en)) {
                en.remove();
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFireworkDamage(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Firework fw && "feu".equals(fw.getPersistentDataContainer().get(plugin.engine().KEY_MOB, PersistentDataType.STRING))) e.setCancelled(true);
    }

    // ------------------------------------------------------------- joueurs
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.boosters().onJoin(p);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            IslandData d = plugin.engine().islandOf(p, false);
            if (d != null) {
                plugin.quests().ensureDaily(d);
                plugin.guardians().ensure(d);
                plugin.quests().remind(p, d);
            }
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { plugin.bars().remove(e.getPlayer()); }

    // ------------------------------------------------------------- menus
    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu m)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() == null || !(e.getClickedInventory().getHolder() instanceof Menu)) return;
        if (e.getWhoClicked() instanceof Player p) m.click(p, e.getRawSlot(), e.getClick());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }
}
