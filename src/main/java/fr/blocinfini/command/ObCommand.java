package fr.blocinfini.command;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.island.StandaloneProvider;
import fr.blocinfini.model.Phase;
import fr.blocinfini.util.Chat;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.*;

/** /ob : commande des joueurs. */
public final class ObCommand implements TabExecutor {
    private final BlocInfini plugin;
    private final Map<UUID, UUID> invites = new HashMap<>(); // invité -> île

    public ObCommand(BlocInfini plugin) { this.plugin = plugin; }

    private static final List<String> SUBS = List.of("menu", "go", "info", "phases", "quetes", "quotidiennes", "reclamer", "ameliorations",
            "prestige", "top", "deplacer", "barre", "inviter", "rejoindre", "exclure", "quitter", "version", "aide");

    /** Alias -> nom de la sous-commande (et de sa permission blocinfini.commande.<nom>). */
    private static final Map<String, String> ALIASES = new HashMap<>();
    static {
        for (String sub : SUBS) ALIASES.put(sub, sub);
        ALIASES.put("creer", "menu");
        for (String x : List.of("tp", "home", "join", "rejoindre-ile")) ALIASES.put(x, "go");
        ALIASES.put("quests", "quetes");
        ALIASES.put("jour", "quotidiennes");
        ALIASES.put("claim", "reclamer");
        ALIASES.put("upgrades", "ameliorations");
        ALIASES.put("classement", "top");
        ALIASES.put("move", "deplacer");
        ALIASES.put("help", "aide");
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Commande réservée aux joueurs. Utilise /oba pour l'administration."); return true; }
        String sub = ALIASES.get(a.length == 0 ? "menu" : a[0].toLowerCase(Locale.ROOT));
        if (sub == null) { help(p, label); return true; }
        if (!p.hasPermission("blocinfini.commande." + sub)) {
            plugin.messages().send(p, "erreur.permission", "&cTu n'as pas la permission d'utiliser cette commande.");
            return true;
        }
        if (sub.equals("aide")) { help(p, label); return true; }
        if (sub.equals("version")) {
            plugin.messages().send(p, "version", "&7Bloc Infini &f%version% &8— &7https://github.com/alexis85160/BlocInfini",
                    "%version%", plugin.getPluginMeta().getVersion());
            return true;
        }
        boolean standalone = plugin.islands() instanceof StandaloneProvider;
        if (sub.equals("rejoindre") && standalone) { join(p); return true; }
        IslandData d = plugin.engine().islandOf(p, standalone && (sub.equals("go") || sub.equals("menu")));
        if (d == null) {
            if (standalone) plugin.messages().send(p, "erreur.pas-d-ile-autonome", "&cTu n'as pas encore de bloc. Fais &e/ob go &cpour en recevoir un !");
            else plugin.messages().send(p, "erreur.pas-d-ile", "&cTu n'as pas d'île. Crée-la avec &e/is create &c: ton Bloc Infini apparaîtra au centre !");
            return true;
        }
        switch (sub) {
            case "menu" -> plugin.menus().main(p, d);
            case "go" -> {
                plugin.islands().teleport(p, d.id, d.blockLocation());
                plugin.messages().send(p, "tp", "&aTéléportation vers ton Bloc Infini...");
            }
            case "info" -> info(p, d);
            case "phases" -> plugin.menus().phases(p, d);
            case "quetes" -> plugin.menus().quests(p, d, 0);
            case "quotidiennes" -> plugin.menus().daily(p, d);
            case "reclamer" -> plugin.quests().claimAll(p, d);
            case "ameliorations" -> plugin.menus().upgrades(p, d);
            case "prestige" -> plugin.menus().prestige(p, d);
            case "top" -> plugin.menus().top(p, d);
            case "barre" -> {
                plugin.bars().toggle(p);
                plugin.messages().send(p, "barre", "&7Barre de progression : %etat%", "%etat%", plugin.bars().disabledFor(p) ? "&cmasquée" : "&aaffichée");
            }
            case "deplacer" -> move(p, d);
            case "inviter" -> invite(p, d, a, standalone);
            case "exclure" -> kick(p, d, a, standalone);
            case "quitter" -> leave(p, d, standalone);
            default -> help(p, label);
        }
        return true;
    }

    /** Aide : chaque ligne qui commence par une commande la propose dans le chat au clic. */
    private void help(Player p, String label) {
        String hover = plugin.messages().get("aide-survol", "&7Clic pour écrire la commande");
        for (String line : plugin.messages().list("aide", List.of(
                "&6&l✦ Bloc Infini &7— commandes &8(clique sur une ligne)",
                "&e/%l% &7: ouvrir le menu",
                "&e/%l% go &7: aller à ton bloc",
                "&e/%l% info &7: ta progression",
                "&e/%l% phases &7: toutes les phases",
                "&e/%l% quetes &7: quêtes de l'île (&e/%l% quotidiennes&7)",
                "&e/%l% reclamer &7: réclamer toutes les quêtes terminées",
                "&e/%l% ameliorations &7: améliorer ton bloc",
                "&e/%l% prestige &7: renaître avec des bonus",
                "&e/%l% top &7: classement",
                "&e/%l% deplacer &7: déplacer le bloc là où tu regardes (chef)",
                "&e/%l% barre &7: afficher/masquer la barre de progression"), "%l%", label)) {
            String plain = Text.strip(line).trim();
            String command = null;
            if (plain.startsWith("/")) {
                int cut = plain.indexOf(" :");
                command = (cut > 0 ? plain.substring(0, cut) : plain).trim();
            }
            if (command == null) p.sendMessage(line);
            else Chat.clickable(p, line, hover, command + " ", false);
        }
    }

    private void info(Player p, IslandData d) {
        Phase ph = plugin.engine().phase(d);
        for (String line : plugin.messages().list("info", List.of(
                "&6&l✦ %ile% &7— Bloc Infini",
                "&7Phase : %phase% &8(%numero%/%total%)",
                "&7Progression : %barre% &f%blocs%&7/&f%requis%",
                "&7Blocs cassés au total : &f%totalblocs%",
                "&7Prestige : &d%prestige%",
                "&7Multiplicateur d'argent : &6x%argent%",
                "&7Chance de coffre : &e%coffre%%"),
                "%ile%", d.name, "%phase%", Text.color(ph.name), "%numero%", ph.index + 1, "%total%", plugin.registry().phases.size(),
                "%barre%", Text.bar((double) d.blocksInPhase / ph.required, 20, "&a", "&8"), "%blocs%", Text.num(d.blocksInPhase),
                "%requis%", Text.num(ph.required), "%totalblocs%", Text.num(d.totalBlocks),
                "%prestige%", d.prestige == 0 ? "-" : Text.roman(d.prestige),
                "%argent%", Text.num(plugin.engine().moneyMultiplier(d)), "%coffre%", Text.num(plugin.engine().chestChance(d, ph))))
            p.sendMessage(line);
    }

    private void move(Player p, IslandData d) {
        if (!plugin.islands().isLeader(p, d.id) && !p.hasPermission("blocinfini.admin")) {
            plugin.messages().send(p, "deplacer.chef", "&cSeul le chef de l'île peut déplacer le bloc."); return;
        }
        if (d.guardianActive) { plugin.messages().send(p, "deplacer.gardien", "&cImpossible pendant un combat de gardien."); return; }
        Block target = p.getTargetBlockExact(6);
        if (target == null) { plugin.messages().send(p, "deplacer.vise", "&cRegarde le bloc à remplacer (6 blocs max)."); return; }
        Location l = target.getLocation();
        if (!plugin.islands().isInside(d.id, l)) { plugin.messages().send(p, "deplacer.hors-ile", "&cCe bloc n'est pas sur ton île."); return; }
        if (plugin.store().atBlock(l) != null) { plugin.messages().send(p, "deplacer.deja", "&cC'est déjà un Bloc Infini."); return; }
        // jamais à la place d'un coffre, d'un four, d'un panneau... ni d'un bloc incassable
        if (target.getState() instanceof TileState || target.getType().getHardness() < 0) {
            plugin.messages().send(p, "deplacer.interdit", "&cImpossible de remplacer ce bloc (coffre, four, panneau, bloc incassable...).");
            return;
        }
        Location old = d.blockLocation();
        if (old != null) {
            plugin.engine().removeSupport(d, old);
            old.getBlock().setType(org.bukkit.Material.AIR, false);
        }
        plugin.holograms().remove(d);
        plugin.store().moveBlock(d, l);
        plugin.engine().generate(d, true);
        plugin.dynmap().update(d);
        plugin.messages().send(p, "deplacer.ok", "&aLe Bloc Infini a été déplacé !");
    }

    private void invite(Player p, IslandData d, String[] a, boolean standalone) {
        if (!standalone) { plugin.messages().send(p, "equipe.ssb", "&7Les équipes se gèrent avec &e/is invite&7."); return; }
        if (a.length < 2) { plugin.messages().send(p, "equipe.usage-inviter", "&cUsage : /ob inviter <joueur>"); return; }
        Player t = Bukkit.getPlayerExact(a[1]);
        if (t == null || t == p) { plugin.messages().send(p, "erreur.joueur", "&cJoueur introuvable."); return; }
        invites.put(t.getUniqueId(), d.id);
        plugin.messages().send(p, "equipe.invite", "&aInvitation envoyée à &f%joueur%&a.", "%joueur%", t.getName());
        plugin.messages().send(t, "equipe.invite-recue", "&f%joueur% &at'invite sur son Bloc Infini ! Tape &e/ob rejoindre&a.", "%joueur%", p.getName());
    }

    private void join(Player p) {
        UUID island = invites.remove(p.getUniqueId());
        if (island == null) { plugin.messages().send(p, "equipe.pas-invite", "&cTu n'as aucune invitation."); return; }
        StandaloneProvider sp = (StandaloneProvider) plugin.islands();
        if (sp.islandOf(p) != null) { plugin.messages().send(p, "equipe.deja", "&cTu fais déjà partie d'une île. Fais &e/ob quitter &cd'abord."); return; }
        sp.addMember(island, p.getUniqueId());
        plugin.messages().send(p, "equipe.rejoint", "&aTu as rejoint l'île !");
        IslandData d = plugin.store().get(island);
        if (d != null) plugin.islands().teleport(p, island, d.blockLocation());
    }

    private void kick(Player p, IslandData d, String[] a, boolean standalone) {
        if (!standalone) { plugin.messages().send(p, "equipe.ssb", "&7Les équipes se gèrent avec &e/is kick&7."); return; }
        if (!plugin.islands().isLeader(p, d.id) || a.length < 2) { plugin.messages().send(p, "equipe.usage-exclure", "&cUsage (chef) : /ob exclure <joueur>"); return; }
        UUID t = Bukkit.getOfflinePlayer(a[1]).getUniqueId();
        if (((StandaloneProvider) plugin.islands()).removeMember(d.id, t)) plugin.messages().send(p, "equipe.exclu", "&a%joueur% a été exclu.", "%joueur%", a[1]);
        else plugin.messages().send(p, "erreur.joueur", "&cJoueur introuvable.");
    }

    private void leave(Player p, IslandData d, boolean standalone) {
        if (!standalone) { plugin.messages().send(p, "equipe.ssb", "&7Les équipes se gèrent avec &e/is leave&7."); return; }
        if (plugin.islands().isLeader(p, d.id)) { plugin.messages().send(p, "equipe.chef-quitte", "&cLe chef ne peut pas quitter son île."); return; }
        ((StandaloneProvider) plugin.islands()).removeMember(d.id, p.getUniqueId());
        plugin.messages().send(p, "equipe.quitte", "&7Tu as quitté l'île.");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1) {
            List<String> out = new ArrayList<>();
            for (String x : SUBS) if (x.startsWith(a[0].toLowerCase(Locale.ROOT))) out.add(x);
            return out;
        }
        return null;
    }
}
