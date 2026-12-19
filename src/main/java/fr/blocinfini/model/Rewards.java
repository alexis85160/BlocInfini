package fr.blocinfini.model;

import fr.blocinfini.hook.VaultHook;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Récompenses : argent, xp, objets, commandes (console), et un message. */
public final class Rewards {
    public static final Rewards NONE = new Rewards(0, 0, List.of(), List.of(), List.of());
    public final double money;
    public final int xp;
    public final List<ItemSpec> items;
    public final List<String> commands;
    public final List<String> lines; // description affichée dans les menus

    public Rewards(double money, int xp, List<ItemSpec> items, List<String> commands, List<String> lines) {
        this.money = money; this.xp = xp; this.items = items; this.commands = commands; this.lines = lines;
    }

    public static Rewards from(ConfigurationSection s) {
        if (s == null) return NONE;
        List<String> lines = new ArrayList<>(s.getStringList("affichage"));
        return new Rewards(s.getDouble("argent"), s.getInt("xp"), ItemSpec.list(s, "objets"),
                s.getStringList("commandes"), lines);
    }

    public static Rewards from(Object o) {
        if (o instanceof ConfigurationSection cs) return from(cs);
        if (o instanceof Map<?, ?> m) {
            double money = ItemSpec.toDouble(m.get("argent"), 0);
            int xp = ItemSpec.toInt(m.get("xp"), 0);
            List<ItemSpec> items = m.get("objets") instanceof List<?> l ? ItemSpec.list(l) : List.of();
            List<String> cmds = new ArrayList<>();
            if (m.get("commandes") instanceof List<?> l) for (Object x : l) cmds.add(String.valueOf(x));
            List<String> lines = new ArrayList<>();
            if (m.get("affichage") instanceof List<?> l) for (Object x : l) lines.add(String.valueOf(x));
            return new Rewards(money, xp, items, cmds, lines);
        }
        return NONE;
    }

    public boolean isEmpty() { return money <= 0 && xp <= 0 && items.isEmpty() && commands.isEmpty(); }

    /** Lignes lisibles pour les menus. */
    public List<String> describe() {
        if (!lines.isEmpty()) return Text.color(lines);
        List<String> out = new ArrayList<>();
        if (money > 0) out.add(Text.color("&8• &6" + Text.num(money) + " $"));
        if (xp > 0) out.add(Text.color("&8• &a" + xp + " points d'XP"));
        for (ItemSpec s : items) out.add(Text.color("&8• &f") + s.display());
        if (!commands.isEmpty() && out.isEmpty()) out.add(Text.color("&8• &dRécompense spéciale"));
        return out;
    }

    public void give(Player p, double moneyMultiplier) {
        if (money > 0) VaultHook.deposit(p, money * moneyMultiplier);
        if (xp > 0) p.giveExp(xp);
        for (ItemSpec s : items) {
            ItemStack it = s.create();
            if (it == null) continue;
            for (ItemStack left : p.getInventory().addItem(it).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), left);
            }
        }
        for (String c : commands) {
            String cmd = c.replace("%joueur%", p.getName()).replace("%player%", p.getName())
                    .replace("%uuid%", p.getUniqueId().toString());
            if (cmd.startsWith("/")) cmd = cmd.substring(1);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        }
    }
}
