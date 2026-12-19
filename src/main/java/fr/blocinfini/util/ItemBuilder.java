package fr.blocinfini.util;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ItemBuilder {
    private final ItemStack item;
    private final ItemMeta meta;

    public ItemBuilder(Material m) { this(new ItemStack(m == null ? Material.STONE : m)); }

    public ItemBuilder(ItemStack base) {
        this.item = base.clone();
        this.meta = item.getItemMeta();
    }

    public static Material mat(String name, Material def) {
        if (name == null) return def;
        Material m = Material.matchMaterial(name.trim());
        return m == null ? def : m;
    }

    public ItemBuilder name(String n) { if (meta != null) meta.setDisplayName(Text.color(n)); return this; }

    public ItemBuilder lore(List<String> l) {
        if (meta != null) {
            List<String> out = new ArrayList<>();
            for (String s : l) for (String part : s.split("\n")) out.add(Text.color(part));
            meta.setLore(out);
        }
        return this;
    }

    public ItemBuilder lore(String... l) { return lore(List.of(l)); }

    public ItemBuilder amount(int a) { item.setAmount(Math.max(1, Math.min(64, a))); return this; }

    public ItemBuilder glow(boolean g) {
        if (g && meta != null) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        return this;
    }

    public ItemBuilder hideAll() {
        if (meta != null) meta.addItemFlags(ItemFlag.values());
        return this;
    }

    public ItemBuilder owner(UUID uuid) {
        if (meta instanceof SkullMeta sm && uuid != null) {
            OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
            sm.setOwningPlayer(op);
        }
        return this;
    }

    public ItemStack build() {
        if (meta != null) item.setItemMeta(meta);
        return item;
    }
}
