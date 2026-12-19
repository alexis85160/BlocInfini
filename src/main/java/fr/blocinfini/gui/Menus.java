package fr.blocinfini.gui;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.game.Boosters;
import fr.blocinfini.hook.ItemsAdderHook;
import fr.blocinfini.hook.VaultHook;
import fr.blocinfini.model.*;
import fr.blocinfini.util.ItemBuilder;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Tous les menus du plugin. */
public final class Menus {
    private final BlocInfini plugin;

    public Menus(BlocInfini plugin) { this.plugin = plugin; }

    private String t(String key, String def, Object... kv) { return plugin.messages().get("menus." + key, def, kv); }

    private List<String> l(String key, List<String> def, Object... kv) { return plugin.messages().list("menus." + key, def, kv); }

    private Material glass() { return ItemBuilder.mat(plugin.getConfig().getString("menus.vitre", "BLACK_STAINED_GLASS_PANE"), Material.BLACK_STAINED_GLASS_PANE); }

    private ItemStack back() { return new ItemBuilder(Material.ARROW).name(t("retour", "&7« Retour")).build(); }

    private static String pretty(String id) {
        String n = ItemsAdderHook.isIa(id) ? id.substring(id.lastIndexOf(':') + 1) : id;
        n = n.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    // ----------------------------------------------------------------- principal
    public void main(Player p, IslandData d) {
        Menu m = new Menu(t("principal.titre", "&8✦ &6Bloc Infini &8✦"), 5);
        Phase ph = plugin.engine().phase(d);
        double ratio = (double) d.blocksInPhase / ph.required;

        List<String> islandLore = new ArrayList<>(l("principal.ile.lore", List.of(
                "&7Prestige : &d%prestige%",
                "&7Blocs cassés : &f%total%",
                "&7Coffres ouverts : &f%coffres%",
                "&7Mobs vaincus : &f%mobs%",
                "&7Gardiens vaincus : &f%gardiens%",
                "&7Argent gagné : &6%argent%$",
                "&7Ta contribution : &f%contribution% &7blocs"),
                "%prestige%", d.prestige == 0 ? "-" : Text.roman(d.prestige), "%total%", Text.num(d.totalBlocks),
                "%coffres%", Text.num(d.chestsOpened), "%mobs%", Text.num(d.mobsKilled),
                "%gardiens%", Text.num(d.guardiansKilled), "%argent%", Text.num(d.moneyEarned),
                "%contribution%", Text.num(d.contribution(p.getUniqueId()))));
        List<Map.Entry<UUID, Long>> best = d.topContributors(3);
        if (best.size() > 1) {
            islandLore.add("");
            islandLore.add(t("principal.ile.contributeurs", "&7Meilleurs casseurs :"));
            for (Map.Entry<UUID, Long> en : best) {
                String n = Bukkit.getOfflinePlayer(en.getKey()).getName();
                islandLore.add(Text.color("&8 • &f" + (n == null ? "?" : n) + " &7" + Text.num(en.getValue())));
            }
        }
        m.set(4, new ItemBuilder(Material.PLAYER_HEAD).owner(d.owner).name(t("principal.ile.nom", "&e&l%ile%", "%ile%", d.name))
                .lore(islandLore).build());

        List<String> phaseLore = new ArrayList<>(Text.color(ph.description));
        phaseLore.addAll(l("principal.phase.lore", List.of(
                "",
                "&7Progression : %barre%",
                "&f%blocs% &7/ &f%requis% &7blocs &8(&e%pourcent%&8)",
                "",
                "&7Chance de coffre : &e%coffre%%",
                "&7Multiplicateur d'argent : &6x%argent%",
                "%etat%"),
                "%barre%", Text.bar(ratio, 25, "&a", "&8"), "%blocs%", Text.num(d.blocksInPhase), "%requis%", Text.num(ph.required),
                "%pourcent%", Text.percent(ratio), "%coffre%", Text.num(plugin.engine().chestChance(d, ph)),
                "%argent%", Text.num(plugin.engine().moneyMultiplier(d)),
                "%etat%", d.guardianActive ? Text.color("&c⚔ Un gardien bloque la suite !") : d.finished ? Text.color("&a✔ Toutes les phases terminées") : ""));
        m.set(13, new ItemBuilder(ph.icon).name(t("principal.phase.nom", "%couleur%&l%phase% &8(%numero%/%total%)",
                "%couleur%", ph.color, "%phase%", Text.strip(ph.name), "%numero%", ph.index + 1, "%total%", plugin.registry().phases.size()))
                .lore(phaseLore).glow(true).hideAll().build(), (pl, c) -> phases(pl, d));

        m.set(19, new ItemBuilder(Material.BOOK).name(t("principal.phases.nom", "&b&lLes phases"))
                .lore(l("principal.phases.lore", List.of("&7Découvre toutes les phases,", "&7leurs blocs, coffres et gardiens.", "", "&e» Clic pour ouvrir"))).build(),
                (pl, c) -> phases(pl, d));
        long ready = countReady(d);
        m.set(21, new ItemBuilder(Material.WRITABLE_BOOK).name(t("principal.quetes.nom", "&a&lQuêtes"))
                .lore(l("principal.quetes.lore", List.of("&7Accomplis des défis pour", "&7gagner des récompenses.", "", "&7À réclamer : &a%pret%", "", "&e» Clic pour ouvrir"),
                        "%pret%", ready)).glow(ready > 0).build(), (pl, c) -> quests(pl, d, 0));
        m.set(23, new ItemBuilder(Material.ANVIL).name(t("principal.ameliorations.nom", "&6&lAméliorations"))
                .lore(l("principal.ameliorations.lore", List.of("&7Rends ton bloc plus généreux :", "&7coffres, butin, argent, XP...", "", "&e» Clic pour ouvrir"))).build(),
                (pl, c) -> upgrades(pl, d));
        m.set(25, new ItemBuilder(Material.NETHER_STAR).name(t("principal.prestige.nom", "&d&lPrestige"))
                .lore(l("principal.prestige.lore", List.of("&7Recommence depuis la phase 1", "&7avec des bonus permanents.", "", "&7Prestige actuel : &d%prestige%", "", "&e» Clic pour ouvrir"),
                        "%prestige%", d.prestige == 0 ? "-" : Text.roman(d.prestige))).glow(d.finished).build(), (pl, c) -> prestige(pl, d));
        m.set(29, new ItemBuilder(Material.GOLDEN_HELMET).name(t("principal.top.nom", "&e&lClassement"))
                .lore(l("principal.top.lore", List.of("&7Les meilleures îles du serveur.", "", "&e» Clic pour ouvrir"))).hideAll().build(), (pl, c) -> top(pl, d));
        m.set(31, new ItemBuilder(Material.ENDER_PEARL).name(t("principal.tp.nom", "&3&lAller à mon bloc"))
                .lore(l("principal.tp.lore", List.of("&7Te téléporte sur ton île.", "", "&e» Clic pour y aller"))).build(), (pl, c) -> {
            pl.closeInventory();
            plugin.islands().teleport(pl, d.id, d.blockLocation());
        });
        m.set(33, new ItemBuilder(Material.BEACON).name(t("principal.boosters.nom", "&e&lBoosters actifs"))
                .lore(boosterLore()).build());
        boolean off = plugin.bars().disabledFor(p);
        m.set(40, new ItemBuilder(off ? Material.GRAY_DYE : Material.LIME_DYE).name(t("principal.barre.nom", "&f&lBarre de progression"))
                .lore(l("principal.barre.lore", List.of("&7Affichée : %etat%", "", "&e» Clic pour changer"),
                        "%etat%", off ? Text.color("&cnon") : Text.color("&aoui"))).build(), (pl, c) -> {
            plugin.bars().toggle(pl);
            main(pl, d);
        });
        m.fill(glass());
        m.open(p);
    }

    private List<String> boosterLore() {
        List<String> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Boosters.Active a : plugin.boosters().active()) {
            if (a.end() < now) continue;
            out.add(Text.color("&8• " + a.name() + " &ex" + Text.num(a.mult()) + " &7(" + Text.duration((a.end() - now) / 1000) + ")"));
        }
        if (out.isEmpty()) out.add(t("principal.boosters.aucun", "&7Aucun booster en ce moment."));
        return out;
    }

    private long countReady(IslandData d) { return plugin.quests().readyCount(d); }

    // ----------------------------------------------------------------- phases
    public void phases(Player p, IslandData d) {
        List<Phase> all = plugin.registry().phases;
        int rows = Math.min(6, Math.max(3, (all.size() + 8) / 7 + 2));
        Menu m = new Menu(t("phases.titre", "&8Les phases du Bloc Infini"), rows);
        int[] slots = innerSlots(rows);
        boolean hide = plugin.getConfig().getBoolean("menus.cacher-phases-verrouillees", false);
        for (int i = 0; i < all.size() && i < slots.length; i++) {
            Phase ph = all.get(i);
            boolean done = d.finished || i < d.phase;
            boolean current = i == d.phase && !d.finished;
            boolean locked = !done && !current;
            if (d.finished) { done = true; current = false; locked = false; }
            List<String> lore = new ArrayList<>(Text.color(ph.description));
            lore.add("");
            lore.add(t("phases.requis", "&7Blocs à casser : &f%n%", "%n%", Text.num(ph.required)));
            if (!(locked && hide)) {
                lore.add(t("phases.blocs", "&7Blocs principaux :"));
                lore.addAll(topBlocks(ph, 6));
                if (ph.chestChance > 0) lore.add(t("phases.coffre", "&7Chance de coffre : &e%n%%", "%n%", Text.num(ph.chestChance)));
                if (!ph.mobs.isEmpty()) {
                    List<String> mobs = new ArrayList<>();
                    for (EntityType et : ph.mobs.items()) mobs.add(pretty(et.name()));
                    lore.add(t("phases.mobs", "&7Créatures : &f%liste%", "%liste%", String.join(", ", mobs.subList(0, Math.min(5, mobs.size())))));
                }
                if (ph.guardian != null) lore.add(t("phases.gardien", "&7Gardien : %nom% &8(%vie% ❤)", "%nom%", Text.color(ph.guardian.name), "%vie%", Text.num(ph.guardian.health)));
            }
            lore.add("");
            if (done) lore.add(t("phases.etat-fini", "&a✔ Terminée"));
            else if (current) lore.add(t("phases.etat-en-cours", "&e➜ En cours : &f%blocs%&7/&f%requis%", "%blocs%", Text.num(d.blocksInPhase), "%requis%", Text.num(ph.required)));
            else lore.add(t("phases.etat-verrouille", "&c✖ Verrouillée"));
            Material icon = locked && hide ? Material.GRAY_STAINED_GLASS : ph.icon;
            String name = locked && hide ? t("phases.inconnue", "&8??? &7(phase %n%)", "%n%", i + 1)
                    : Text.color(ph.color + "&l" + Text.strip(ph.name) + " &8(" + (i + 1) + ")");
            m.set(slots[i], new ItemBuilder(icon).name(name).lore(lore).glow(current).hideAll().amount(Math.min(64, i + 1)).build());
        }
        m.set((rows - 1) * 9 + 4, back(), (pl, c) -> main(pl, d));
        m.fill(glass());
        m.open(p);
    }

    private List<String> topBlocks(Phase ph, int n) {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < ph.blocks.size(); i++) idx.add(i);
        idx.sort((a, b) -> Double.compare(ph.blocks.weight(b), ph.blocks.weight(a)));
        List<String> out = new ArrayList<>();
        for (int k = 0; k < Math.min(n, idx.size()); k++) {
            int i = idx.get(k);
            double pct = ph.blocks.weight(i) / ph.blocks.total() * 100;
            out.add(Text.color("&8 • &f" + pretty(ph.blocks.items().get(i)) + " &7" + Text.num(pct) + "%"));
        }
        if (ph.blocks.size() > n) out.add(Text.color("&8 • &7... et " + (ph.blocks.size() - n) + " autres"));
        return out;
    }

    private static int[] innerSlots(int rows) {
        List<Integer> s = new ArrayList<>();
        for (int r = 1; r < rows - 1; r++) for (int c = 1; c < 8; c++) s.add(r * 9 + c);
        return s.stream().mapToInt(Integer::intValue).toArray();
    }

    // ----------------------------------------------------------------- quêtes
    public void quests(Player p, IslandData d, int page) {
        List<Quest> list = new ArrayList<>(plugin.registry().quests.values());
        Menu m = new Menu(t("quetes.titre", "&8Quêtes de l'île"), 6);
        int[] slots = innerSlots(6);
        int per = slots.length;
        int pages = Math.max(1, (list.size() + per - 1) / per);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < per; i++) {
            int qi = page * per + i;
            if (qi >= list.size()) break;
            Quest q = list.get(qi);
            m.set(slots[i], questItem(d, q), (pl, c) -> { if (plugin.quests().claim(pl, d, q)) quests(pl, d, 0); });
        }
        final int pg = page;
        if (page > 0) m.set(45, new ItemBuilder(Material.ARROW).name(t("page-precedente", "&7« Page précédente")).build(), (pl, c) -> quests(pl, d, pg - 1));
        if (page < pages - 1) m.set(53, new ItemBuilder(Material.ARROW).name(t("page-suivante", "&7Page suivante »")).build(), (pl, c) -> quests(pl, d, pg + 1));
        m.set(48, back(), (pl, c) -> main(pl, d));
        long ready = countReady(d);
        m.set(49, new ItemBuilder(ready > 0 ? Material.CHEST_MINECART : Material.MINECART).name(t("quetes.tout.nom", "&a&lTout réclamer"))
                .lore(l("quetes.tout.lore", List.of("&7Réclame d'un coup toutes les", "&7récompenses disponibles.", "", "&7À réclamer : &a%pret%", "", "&e» Clic pour réclamer"),
                        "%pret%", ready)).glow(ready > 0).build(), (pl, c) -> {
            plugin.quests().claimAll(pl, d);
            quests(pl, d, pg);
        });
        m.set(50, new ItemBuilder(Material.CLOCK).name(t("quetes.quotidiennes.nom", "&e&lQuêtes du jour"))
                .lore(l("quetes.quotidiennes.lore", List.of("&7De nouveaux défis chaque jour !", "", "&e» Clic pour ouvrir"))).build(), (pl, c) -> daily(pl, d));
        m.fill(glass());
        m.open(p);
    }

    public void daily(Player p, IslandData d) {
        Menu m = new Menu(t("quetes.quotidiennes.titre", "&8Quêtes du jour"), 3);
        List<Quest> list = plugin.quests().daily();
        int[] slots = {11, 13, 15, 10, 12, 14, 16};
        if (list.size() > 3) slots = new int[]{10, 11, 12, 13, 14, 15, 16};
        for (int i = 0; i < list.size() && i < slots.length; i++) {
            Quest q = list.get(i);
            m.set(slots[i], questItem(d, q), (pl, c) -> { if (plugin.quests().claim(pl, d, q)) daily(pl, d); });
        }
        m.set(22, back(), (pl, c) -> quests(pl, d, 0));
        m.fill(glass());
        m.open(p);
    }

    private ItemStack questItem(IslandData d, Quest q) {
        boolean unlocked = plugin.quests().unlocked(d, q);
        boolean claimed = plugin.quests().claimed(d, q);
        long prog = Math.min(q.amount, plugin.quests().progress(d, q));
        boolean done = prog >= q.amount;
        List<String> lore = new ArrayList<>(Text.color(q.description));
        lore.add("");
        lore.add(t("quetes.progression", "&7Progression : %barre% &f%p%&7/&f%o%",
                "%barre%", Text.bar((double) prog / q.amount, 15, "&a", "&8"), "%p%", Text.num(prog), "%o%", Text.num(q.amount)));
        lore.add("");
        lore.add(t("quetes.recompenses", "&7Récompenses :"));
        lore.addAll(q.rewards.describe());
        lore.add("");
        Material icon = q.icon;
        if (claimed) { lore.add(t("quetes.etat-reclamee", "&a✔ Récompense réclamée")); icon = Material.LIME_STAINED_GLASS_PANE; }
        else if (!unlocked) { lore.add(t("quetes.etat-verrouillee", "&c✖ Débloquée en phase %n%", "%n%", q.phaseRequired)); icon = Material.GRAY_DYE; }
        else if (done) lore.add(t("quetes.etat-prete", "&e» Clic pour réclamer !"));
        else lore.add(t("quetes.etat-en-cours", "&7En cours..."));
        return new ItemBuilder(icon).name(Text.color(q.name)).lore(lore).glow(done && !claimed && unlocked).hideAll().build();
    }

    // ----------------------------------------------------------------- améliorations
    public void upgrades(Player p, IslandData d) {
        Collection<Upgrade> list = plugin.registry().upgrades.values();
        Menu m = new Menu(t("ameliorations.titre", "&8Améliorations de l'île"), 5);
        int[] auto = {10, 12, 14, 16, 20, 22, 24, 28, 30, 32, 34, 11, 13, 15, 19, 21, 23, 25};
        int ai = 0;
        for (Upgrade u : list) {
            int slot = u.slot >= 0 ? u.slot : (ai < auto.length ? auto[ai++] : -1);
            if (slot < 0) continue;
            int lvl = d.upgrade(u.key);
            List<String> lore = new ArrayList<>();
            for (String s : u.description) lore.add(Text.color(Text.replace(s, "%valeur%", Text.num(u.value(lvl)),
                    "%suivant%", lvl < u.max() ? Text.num(u.value(lvl + 1)) : "-")));
            lore.add("");
            lore.add(t("ameliorations.niveau", "&7Niveau : &f%n%&7/&f%max% %barre%", "%n%", lvl, "%max%", u.max(),
                    "%barre%", Text.bar((double) lvl / u.max(), u.max(), "&6", "&8")));
            if (lvl < u.max()) {
                Upgrade.Level nx = u.levels.get(lvl);
                lore.add(t("ameliorations.prix", "&7Prix du niveau suivant : &6%prix%$", "%prix%", Text.num(nx.price())));
                if (nx.phaseRequired() > 0) lore.add(t("ameliorations.req-phase", "&7Requiert : &fphase %n%", "%n%", nx.phaseRequired()));
                if (nx.prestigeRequired() > 0) lore.add(t("ameliorations.req-prestige", "&7Requiert : &dprestige %n%", "%n%", nx.prestigeRequired()));
                lore.add("");
                lore.add(t("ameliorations.acheter", "&e» Clic pour acheter &8(ton argent : &6%solde%$&8)", "%solde%", Text.num(VaultHook.balance(p))));
            } else lore.add(t("ameliorations.maximum", "&a✔ Niveau maximum"));
            m.set(slot, new ItemBuilder(u.icon).name(Text.color(u.name)).lore(lore).amount(Math.max(1, lvl)).glow(lvl >= u.max()).hideAll().build(),
                    (pl, c) -> { plugin.engine().buyUpgrade(pl, d, u); upgrades(pl, d); });
        }
        m.set(40, back(), (pl, c) -> main(pl, d));
        m.fill(glass());
        m.open(p);
    }

    // ----------------------------------------------------------------- prestige
    public void prestige(Player p, IslandData d) {
        Menu m = new Menu(t("prestige.titre", "&8Prestige"), 3);
        String[] keys = {"argent", "chance-coffre", "experience", "double-butin"};
        String[] labels = {"Argent", "Chance de coffre", "Expérience", "Double butin"};
        List<String> bonus = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            double per = plugin.getConfig().getDouble("prestige.bonus-par-niveau." + keys[i], 0);
            if (per <= 0) continue;
            bonus.add(Text.color("&8• &f" + labels[i] + " &a+" + Text.num(per) + (keys[i].equals("chance-coffre") || keys[i].equals("double-butin") ? " pt" : "%")
                    + " &7par prestige &8(actuel : &a+" + Text.num(per * d.prestige) + "&8)"));
        }
        m.set(11, new ItemBuilder(Material.ENCHANTED_BOOK).name(t("prestige.info.nom", "&d&lQu'est-ce que le prestige ?"))
                .lore(l("prestige.info.lore", List.of("&7Quand tu as terminé toutes les phases,", "&7tu peux recommencer à la phase 1.",
                        "&7Tu gardes tes améliorations et gagnes", "&7des bonus permanents :", ""))).build());
        ItemStack info = m.getInventory().getItem(11);
        if (info != null) {
            var meta = info.getItemMeta();
            List<String> lore = meta.getLore() == null ? new ArrayList<>() : new ArrayList<>(meta.getLore());
            lore.addAll(bonus);
            meta.setLore(lore);
            info.setItemMeta(meta);
        }
        double cost = plugin.engine().prestigeCost(d);
        List<String> lore = new ArrayList<>(l("prestige.bouton.lore", List.of(
                "&7Prestige actuel : &d%actuel%", "&7Prochain : &d%prochain%", "&7Prix : &6%prix%$", "", "%etat%"),
                "%actuel%", d.prestige == 0 ? "-" : Text.roman(d.prestige), "%prochain%", Text.roman(d.prestige + 1),
                "%prix%", cost <= 0 ? "gratuit" : Text.num(cost),
                "%etat%", d.finished ? Text.color("&e» Clic pour renaître !") : Text.color("&cTermine d'abord toutes les phases.")));
        m.set(15, new ItemBuilder(d.finished ? Material.NETHER_STAR : Material.BARRIER).name(t("prestige.bouton.nom", "&d&lFaire un prestige"))
                .lore(lore).glow(d.finished).build(), (pl, c) -> {
            if (plugin.engine().prestige(pl, d)) pl.closeInventory(); else prestige(pl, d);
        });
        m.set(22, back(), (pl, c) -> main(pl, d));
        m.fill(glass());
        m.open(p);
    }

    // ----------------------------------------------------------------- classement
    public void top(Player p, IslandData d) {
        Menu m = new Menu(t("top.titre", "&8Classement des îles"), 5);
        List<IslandData> top = plugin.store().top(10);
        int[] order = {4, 13, 21, 22, 23, 29, 30, 31, 32, 33};
        for (int i = 0; i < top.size(); i++) {
            IslandData o = top.get(i);
            Phase ph = plugin.engine().phase(o);
            String medal = i == 0 ? "&6&l#1" : i == 1 ? "&f&l#2" : i == 2 ? "&c&l#3" : "&7#" + (i + 1);
            m.set(order[i], new ItemBuilder(Material.PLAYER_HEAD).owner(o.owner).name(Text.color(medal + " &e" + o.name))
                    .lore(l("top.lore", List.of("&7Prestige : &d%prestige%", "&7Phase : %phase%", "&7Blocs cassés : &f%total%"),
                            "%prestige%", o.prestige == 0 ? "-" : Text.roman(o.prestige), "%phase%", o.finished ? Text.color("&aterminé") : Text.color(ph.name),
                            "%total%", Text.num(o.totalBlocks))).build());
        }
        int rank = 0;
        List<IslandData> all = plugin.store().top(Integer.MAX_VALUE);
        for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(d.id)) rank = i + 1;
        m.set(40, new ItemBuilder(Material.COMPASS).name(t("top.toi", "&eTa place : &f%rang%", "%rang%", rank == 0 ? "-" : "#" + rank)).build(),
                (pl, c) -> main(pl, d));
        m.set(36, back(), (pl, c) -> main(pl, d));
        m.fill(glass());
        m.open(p);
    }
}
