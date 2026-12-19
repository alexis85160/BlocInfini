package fr.blocinfini.config;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.util.Text;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * messages.yml. Toute clé absente du fichier est ajoutée automatiquement avec son texte par défaut,
 * pour que le fichier contienne toujours tous les textes modifiables.
 */
public final class Messages {
    /** Version du fichier messages.yml (voir migrate). */
    private static final int VERSION = 2;

    /**
     * Textes par défaut des versions précédentes qui ont changé : s'ils n'ont pas été modifiés
     * par l'admin, on les retire pour que le nouveau texte par défaut s'applique.
     */
    private static final Map<String, Object> OLD_DEFAULTS = Map.of(
            "aide", List.of(
                    "&6&l✦ Bloc Infini &7— commandes",
                    "&e/%l% &7: ouvrir le menu",
                    "&e/%l% go &7: aller à ton bloc",
                    "&e/%l% info &7: ta progression",
                    "&e/%l% phases &7: toutes les phases",
                    "&e/%l% quetes &7: quêtes de l'île (&e/%l% quotidiennes&7)",
                    "&e/%l% ameliorations &7: améliorer ton bloc",
                    "&e/%l% prestige &7: renaître avec des bonus",
                    "&e/%l% top &7: classement",
                    "&e/%l% deplacer &7: déplacer le bloc là où tu regardes (chef)",
                    "&e/%l% barre &7: afficher/masquer la barre de progression"),
            "menus.principal.ile.lore", List.of(
                    "&7Prestige : &d%prestige%",
                    "&7Blocs cassés : &f%total%",
                    "&7Coffres ouverts : &f%coffres%",
                    "&7Mobs vaincus : &f%mobs%",
                    "&7Gardiens vaincus : &f%gardiens%",
                    "&7Argent gagné : &6%argent%$"));

    private final BlocInfini plugin;
    private final File file;
    private YamlConfiguration y;
    private boolean changed;
    private String prefix = "";

    public Messages(BlocInfini plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "messages.yml");
    }

    public void load() {
        y = YamlConfiguration.loadConfiguration(file);
        prefix = y.getString("prefixe", "&8[&6✦ &eBloc Infini&8] &7");
        if (!y.contains("prefixe")) { y.set("prefixe", prefix); changed = true; }
        migrate();
    }

    private void migrate() {
        int v = y.getInt("version", 1);
        if (v >= VERSION) return;
        int n = 0;
        for (Map.Entry<String, Object> e : OLD_DEFAULTS.entrySet()) {
            if (Objects.equals(y.get(e.getKey()), e.getValue())) { y.set(e.getKey(), null); n++; }
        }
        y.set("version", VERSION);
        changed = true;
        if (n > 0) fr.blocinfini.util.Log.info("messages.yml : " + n + " texte(s) par défaut mis à jour pour la version " + VERSION + ".");
    }

    public void flush() {
        if (!changed) return;
        changed = false;
        try { y.save(file); } catch (Exception e) { plugin.getLogger().warning("messages.yml : " + e.getMessage()); }
    }

    public String raw(String key, String def) {
        String v = y.getString(key);
        if (v == null) { y.set(key, def); changed = true; v = def; }
        return v;
    }

    public String get(String key, String def, Object... kv) {
        return Text.color(Text.replace(raw(key, def), kv).replace("%prefixe%", prefix));
    }

    public List<String> list(String key, List<String> def, Object... kv) {
        List<String> v;
        if (!y.contains(key)) { y.set(key, def); changed = true; v = def; }
        else v = y.getStringList(key);
        List<String> out = new ArrayList<>();
        for (String s : v) out.add(Text.color(Text.replace(s, kv)));
        return out;
    }

    public void send(CommandSender to, String key, String def, Object... kv) {
        String s = get(key, def, kv);
        if (s.isEmpty()) return;
        to.sendMessage(Text.color(prefix) + s);
    }

    public void actionBar(Player p, String key, String def, Object... kv) {
        String s = get(key, def, kv);
        if (!s.isEmpty()) p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(s));
    }

    public void title(Player p, String keyBase, String defTitle, String defSub, Object... kv) {
        p.sendTitle(get(keyBase + ".titre", defTitle, kv), get(keyBase + ".sous-titre", defSub, kv), 10, 60, 20);
    }

    public String prefix() { return Text.color(prefix); }

    public void broadcast(String key, String def, Object... kv) {
        String s = get(key, def, kv);
        if (s.isEmpty()) return;
        String full = Text.color(prefix) + s;
        for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) p.sendMessage(full);
        org.bukkit.Bukkit.getConsoleSender().sendMessage(full);
    }
}
