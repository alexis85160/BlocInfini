package fr.blocinfini.command;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.game.Boosters;
import fr.blocinfini.model.LootTable;
import fr.blocinfini.model.Phase;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.UUID;

/** /oba : administration. */
public final class AdminCommand implements TabExecutor {
    private final BlocInfini plugin;

    public AdminCommand(BlocInfini plugin) { this.plugin = plugin; }

    private static final List<String> SUBS = List.of("reload", "phase", "blocs", "prestige", "reset", "booster", "coffre", "gardien",
            "info", "sauvegarder", "voir", "version");

    private void msg(CommandSender s, String m) { s.sendMessage(plugin.messages().prefix() + Text.color(m)); }

    /** Île d'un joueur, connecté ou non. */
    private IslandData target(CommandSender s, String name) {
        Player online = Bukkit.getPlayerExact(name);
        UUID id;
        String shown;
        if (online != null) {
            id = plugin.islands().islandOf(online);
            shown = online.getName();
        } else {
            OfflinePlayer op = Bukkit.getOfflinePlayerIfCached(name);
            if (op == null || (!op.hasPlayedBefore() && !op.isOnline())) { msg(s, "&cJoueur introuvable : " + name); return null; }
            id = plugin.islands().islandOf(op.getUniqueId());
            shown = op.getName() == null ? name : op.getName();
        }
        if (id == null) { msg(s, "&c" + shown + " n'a pas d'île."); return null; }
        IslandData d = plugin.store().getOrCreate(id);
        plugin.engine().refreshMeta(d);
        if (online != null) plugin.engine().ensureBlock(d);
        return d;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            for (String line : List.of(
                    "&6&l✦ Bloc Infini &7— administration",
                    "&e/oba reload &7: recharger toute la config",
                    "&e/oba info <joueur> &7: progression d'une île",
                    "&e/oba voir <joueur> &7: ouvrir le menu de son île",
                    "&e/oba phase <joueur> <numéro> &7: changer la phase",
                    "&e/oba blocs <joueur> <nombre> &7: ajouter des blocs à la phase",
                    "&e/oba prestige <joueur> <niveau> &7: fixer le prestige",
                    "&e/oba reset <joueur> &7: remettre l'île à zéro",
                    "&e/oba gardien <joueur> <tuer|apparaitre> &7: gérer le gardien",
                    "&e/oba coffre <table> [joueur] &7: donner le contenu d'un coffre",
                    "&e/oba booster <ARGENT|COFFRE|XP|BUTIN|BLOCS> <multi> <minutes> &7| &e/oba booster stop",
                    "&e/oba sauvegarder &7: sauvegarder maintenant",
                    "&e/oba version &7: version, mises à jour et intégrations")) s.sendMessage(Text.color(line));
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.reloadAll();
                var r = plugin.registry();
                msg(s, "&aConfiguration rechargée : &f" + r.phases.size() + " &aphases, &f" + r.loot.size() + " &acoffres, &f"
                        + r.quests.size() + " &aquêtes, &f" + r.dailyPool.size() + " &aquêtes du jour, &f" + r.upgrades.size() + " &aaméliorations.");
                if (r.errors.isEmpty()) msg(s, "&aAucune erreur dans les fichiers.");
                else msg(s, "&e" + r.errors.size() + " avertissement(s) :");
                for (String e : r.errors) s.sendMessage(Text.color("&8- &e" + e));
            }
            case "version" -> plugin.versionReport(s);
            case "sauvegarder" -> { plugin.store().saveAll(); msg(s, "&aDonnées sauvegardées."); }
            case "info" -> {
                if (a.length < 2) { msg(s, "&cUsage : /oba info <joueur>"); return true; }
                IslandData d = target(s, a[1]); if (d == null) return true;
                Phase ph = plugin.engine().phase(d);
                msg(s, "&f" + d.name + " &7(" + d.id + ")");
                msg(s, "&7Phase " + (ph.index + 1) + " " + Text.color(ph.name) + " &7: " + d.blocksInPhase + "/" + ph.required
                        + " &8| &7total " + d.totalBlocks + " &8| &7prestige " + d.prestige + " &8| &7gardien " + d.guardianActive + " &8| &7fini " + d.finished);
                msg(s, "&7Bloc : " + (d.hasBlock ? d.world + " " + d.x + " " + d.y + " " + d.z : "aucun") + " &8| &7améliorations " + d.upgrades);
            }
            case "voir" -> {
                if (!(s instanceof Player p) || a.length < 2) { msg(s, "&cUsage (en jeu) : /oba voir <joueur>"); return true; }
                IslandData d = target(s, a[1]); if (d == null) return true;
                plugin.menus().main(p, d);
            }
            case "phase" -> {
                if (a.length < 3) { msg(s, "&cUsage : /oba phase <joueur> <numéro>"); return true; }
                IslandData d = target(s, a[1]); if (d == null) return true;
                int n = parse(a[2], 1);
                plugin.engine().setPhase(d, n - 1);
                msg(s, "&aPhase réglée sur " + Text.color(plugin.engine().phase(d).name) + "&a.");
            }
            case "blocs" -> {
                if (a.length < 3) { msg(s, "&cUsage : /oba blocs <joueur> <nombre>"); return true; }
                IslandData d = target(s, a[1]); if (d == null) return true;
                long n = parse(a[2], 0);
                d.blocksInPhase = Math.max(0, d.blocksInPhase + n);
                d.totalBlocks = Math.max(0, d.totalBlocks + n);
                d.dirty = true;
                plugin.engine().generate(d, true);
                msg(s, "&a" + n + " blocs ajoutés.");
            }
            case "prestige" -> {
                if (a.length < 3) { msg(s, "&cUsage : /oba prestige <joueur> <niveau>"); return true; }
                IslandData d = target(s, a[1]); if (d == null) return true;
                d.prestige = Math.max(0, parse(a[2], 0));
                d.dirty = true;
                plugin.holograms().update(d);
                msg(s, "&aPrestige réglé sur " + d.prestige + ".");
            }
            case "reset" -> {
                if (a.length < 2) { msg(s, "&cUsage : /oba reset <joueur>"); return true; }
                IslandData d = target(s, a[1]); if (d == null) return true;
                plugin.engine().reset(d);
                msg(s, "&aÎle remise à zéro.");
            }
            case "gardien" -> {
                if (a.length < 3) { msg(s, "&cUsage : /oba gardien <joueur> <tuer|apparaitre>"); return true; }
                IslandData d = target(s, a[1]); if (d == null) return true;
                if (a[2].equalsIgnoreCase("tuer")) {
                    if (!d.guardianActive) { msg(s, "&cAucun gardien actif."); return true; }
                    plugin.guardians().remove(d);
                    plugin.engine().advancePhase(d);
                    msg(s, "&aGardien retiré, phase suivante.");
                } else {
                    Phase ph = plugin.engine().phase(d);
                    if (ph.guardian == null) { msg(s, "&cCette phase n'a pas de gardien."); return true; }
                    if (d.blockLocation() == null) { msg(s, "&cLe bloc de cette île n'est pas chargé."); return true; }
                    plugin.guardians().remove(d);
                    d.guardianActive = true;
                    plugin.engine().setBlock(d, d.blockLocation(), ph.sealBlock);
                    plugin.guardians().spawn(d, ph);
                    plugin.holograms().update(d);
                    msg(s, "&aGardien invoqué.");
                }
            }
            case "coffre" -> {
                if (a.length < 2) { msg(s, "&cUsage : /oba coffre <table> [joueur]"); return true; }
                LootTable t = plugin.registry().loot.get(a[1]);
                if (t == null) { msg(s, "&cTable inconnue : " + String.join(", ", plugin.registry().loot.keySet())); return true; }
                Player to = a.length >= 3 ? Bukkit.getPlayerExact(a[2]) : (s instanceof Player sp ? sp : null);
                if (to == null) { msg(s, a.length >= 3 ? "&cJoueur introuvable (il doit être connecté)." : "&cUsage (console) : /oba coffre <table> <joueur>"); return true; }
                plugin.engine().deliver(to, to.getLocation(), plugin.engine().rollLoot(t), true);
                msg(s, "&a" + to.getName() + " a reçu le contenu d'un " + Text.color(t.name) + "&a.");
            }
            case "booster" -> {
                if (a.length >= 2 && a[1].equalsIgnoreCase("stop")) { plugin.boosters().stopAll(); msg(s, "&aBoosters arrêtés."); return true; }
                if (a.length < 4) { msg(s, "&cUsage : /oba booster <ARGENT|COFFRE|XP|BUTIN|BLOCS> <multi> <minutes>"); return true; }
                try {
                    Boosters.Type t = Boosters.Type.valueOf(a[1].toUpperCase(Locale.ROOT));
                    double m = Double.parseDouble(a[2].replace(',', '.'));
                    int min = Integer.parseInt(a[3]);
                    plugin.boosters().start(t, m, min, null);
                } catch (Exception e) { msg(s, "&cParamètres invalides."); }
            }
            default -> msg(s, "&cSous-commande inconnue. /oba");
        }
        return true;
    }

    private static int parse(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1) {
            List<String> out = new ArrayList<>();
            for (String x : SUBS) if (x.startsWith(a[0].toLowerCase(Locale.ROOT))) out.add(x);
            return out;
        }
        if (a.length == 2 && a[0].equalsIgnoreCase("booster")) {
            List<String> out = new ArrayList<>();
            for (Boosters.Type t : Boosters.Type.values()) out.add(t.name());
            out.add("stop");
            return out;
        }
        if (a.length == 2 && a[0].equalsIgnoreCase("coffre")) {
            List<String> out = new ArrayList<>();
            for (String k : plugin.registry().loot.keySet()) if (k.startsWith(a[1].toLowerCase(Locale.ROOT))) out.add(k);
            return out;
        }
        if (a.length == 2 && (a[0].equalsIgnoreCase("reload") || a[0].equalsIgnoreCase("sauvegarder") || a[0].equalsIgnoreCase("version"))) return List.of();
        if (a.length == 3 && a[0].equalsIgnoreCase("gardien")) return List.of("tuer", "apparaitre");
        return null;
    }
}
