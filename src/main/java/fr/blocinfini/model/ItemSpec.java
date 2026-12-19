package fr.blocinfini.model;

import fr.blocinfini.hook.ItemsAdderHook;
import fr.blocinfini.util.ItemBuilder;
import fr.blocinfini.util.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Un objet décrit dans la config : matériau ou itemsadder:ns:id, quantité min/max, nom, lore, enchantements. */
public final class ItemSpec {
    public final String id;
    public final int min, max;
    public final double weight;
    public final String name;
    public final List<String> lore;
    public final Map<String, Integer> enchants;

    public ItemSpec(String id, int min, int max, double weight, String name, List<String> lore, Map<String, Integer> enchants) {
        this.id = id; this.min = min; this.max = Math.max(min, max); this.weight = weight;
        this.name = name; this.lore = lore; this.enchants = enchants;
    }

    @SuppressWarnings("unchecked")
    public static ItemSpec fromMap(Map<?, ?> m) {
        Object idO = m.containsKey("objet") ? m.get("objet") : m.get("item");
        if (idO == null) return null;
        int min = toInt(m.get("min"), toInt(m.get("quantite"), 1));
        int max = toInt(m.get("max"), min);
        double w = toDouble(m.get("poids"), 10);
        String name = m.get("nom") == null ? null : String.valueOf(m.get("nom"));
        List<String> lore = new ArrayList<>();
        if (m.get("lore") instanceof List<?> l) for (Object o : l) lore.add(String.valueOf(o));
        Map<String, Integer> ench = new LinkedHashMap<>();
        if (m.get("enchantements") instanceof Map<?, ?> em) {
            for (Map.Entry<?, ?> e : em.entrySet()) ench.put(String.valueOf(e.getKey()), toInt(e.getValue(), 1));
        }
        return new ItemSpec(String.valueOf(idO), min, max, w, name, lore, ench);
    }

    public static List<ItemSpec> list(List<?> raw) {
        List<ItemSpec> out = new ArrayList<>();
        if (raw == null) return out;
        for (Object o : raw) {
            if (o instanceof Map<?, ?> m) {
                ItemSpec s = fromMap(m);
                if (s != null) out.add(s);
            } else if (o instanceof String s) {
                // format court "DIAMOND 3"
                String[] p = s.trim().split("\\s+");
                int a = p.length > 1 ? toInt(p[1], 1) : 1;
                out.add(new ItemSpec(p[0], a, a, 10, null, List.of(), Map.of()));
            }
        }
        return out;
    }

    public static List<ItemSpec> list(ConfigurationSection parent, String path) {
        return parent == null ? new ArrayList<>() : list(parent.getList(path));
    }

    public ItemStack create() {
        int amount = min >= max ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
        ItemStack base;
        if (ItemsAdderHook.isIa(id)) {
            base = ItemsAdderHook.item(id);
            if (base == null) return null;
        } else {
            Material m = Material.matchMaterial(id);
            if (m == null || !m.isItem() || m.isAir()) return null;
            base = new ItemStack(m);
        }
        base.setAmount(Math.max(1, Math.min(base.getMaxStackSize(), amount)));
        ItemMeta meta = base.getItemMeta();
        if (meta != null) {
            if (name != null) meta.setDisplayName(Text.color(name));
            if (!lore.isEmpty()) meta.setLore(Text.color(lore));
            for (Map.Entry<String, Integer> e : enchants.entrySet()) {
                Enchantment en = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(e.getKey().toLowerCase(Locale.ROOT)));
                if (en == null) continue;
                if (meta instanceof EnchantmentStorageMeta esm) esm.addStoredEnchant(en, e.getValue(), true);
                else meta.addEnchant(en, e.getValue(), true);
            }
            base.setItemMeta(meta);
        }
        return base;
    }

    public ItemStack icon() {
        ItemStack it = ItemsAdderHook.isIa(id) ? ItemsAdderHook.item(id) : null;
        if (it == null) it = new ItemStack(ItemBuilder.mat(id, Material.PAPER));
        return it;
    }

    public String display() {
        if (name != null) return Text.color(name);
        String n = ItemsAdderHook.isIa(id) ? id.substring(id.lastIndexOf(':') + 1) : id;
        n = n.toLowerCase(Locale.ROOT).replace('_', ' ');
        return (min == max ? min : min + "-" + max) + "x " + n;
    }

    static int toInt(Object o, int def) {
        if (o == null) return def;
        try { return (int) Double.parseDouble(String.valueOf(o).trim()); } catch (Exception e) { return def; }
    }

    static double toDouble(Object o, double def) {
        if (o == null) return def;
        try { return Double.parseDouble(String.valueOf(o).trim().replace(',', '.')); } catch (Exception e) { return def; }
    }
}
