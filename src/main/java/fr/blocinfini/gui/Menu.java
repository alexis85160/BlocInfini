package fr.blocinfini.gui;

import fr.blocinfini.util.ItemBuilder;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** Menu simple : chaque case peut avoir une action. Tous les clics sont annulés. */
public class Menu implements InventoryHolder {
    private final Inventory inv;
    private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();

    public Menu(String title, int rows) {
        inv = Bukkit.createInventory(this, rows * 9, Text.color(title));
    }

    @Override public Inventory getInventory() { return inv; }

    public void set(int slot, ItemStack it) { if (slot >= 0 && slot < inv.getSize()) inv.setItem(slot, it); }

    public void set(int slot, ItemStack it, BiConsumer<Player, ClickType> action) {
        set(slot, it);
        if (slot >= 0 && slot < inv.getSize()) actions.put(slot, action);
    }

    public void fill(Material glass) {
        ItemStack pane = new ItemBuilder(glass).name(" ").build();
        for (int i = 0; i < inv.getSize(); i++) if (inv.getItem(i) == null) inv.setItem(i, pane);
    }

    public void border(Material glass) {
        ItemStack pane = new ItemBuilder(glass).name(" ").build();
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            int r = i / 9, c = i % 9;
            if (r == 0 || r == size / 9 - 1 || c == 0 || c == 8) if (inv.getItem(i) == null) inv.setItem(i, pane);
        }
    }

    public void click(Player p, int slot, ClickType type) {
        BiConsumer<Player, ClickType> a = actions.get(slot);
        if (a != null) {
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
            a.accept(p, type);
        }
    }

    public void open(Player p) { p.openInventory(inv); }
}
