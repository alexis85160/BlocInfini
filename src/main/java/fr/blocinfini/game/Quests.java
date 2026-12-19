package fr.blocinfini.game;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.model.Quest;
import fr.blocinfini.util.Chat;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.util.*;

/** Quêtes d'histoire (une fois par île, remises à zéro au prestige si voulu) et quêtes du jour. */
public final class Quests {
    private final BlocInfini plugin;
    private String cachedDay = "";
    private List<Quest> cachedDaily = List.of();

    public Quests(BlocInfini plugin) { this.plugin = plugin; }

    public static String today() { return LocalDate.now().toString(); }

    public List<Quest> daily() {
        String day = today();
        if (!day.equals(cachedDay)) {
            cachedDay = day;
            List<Quest> pool = new ArrayList<>(plugin.registry().dailyPool.values());
            Collections.shuffle(pool, new Random(day.hashCode() * 31L + pool.size()));
            cachedDaily = new ArrayList<>(pool.subList(0, Math.min(plugin.registry().dailyCount, pool.size())));
        }
        return cachedDaily;
    }

    public void resetCache() { cachedDay = ""; }

    public void ensureDaily(IslandData d) {
        String day = today();
        if (!day.equals(d.dailyDate)) {
            d.dailyDate = day;
            d.dailyProgress.clear();
            d.dailyClaimed.clear();
            d.dirty = true;
        }
    }

    public long progress(IslandData d, Quest q) {
        if (q.daily) { ensureDaily(d); return d.dailyProgress.getOrDefault(q.key, 0L); }
        if (q.type == Quest.Type.ATTEINDRE_PHASE) return d.finished ? Long.MAX_VALUE : d.phase + 1;
        if (q.type == Quest.Type.PRESTIGE) return d.prestige;
        return d.questProgress.getOrDefault(q.key, 0L);
    }

    public boolean claimed(IslandData d, Quest q) {
        if (q.daily) { ensureDaily(d); return d.dailyClaimed.contains(q.key); }
        return d.questsClaimed.contains(q.key);
    }

    public boolean unlocked(IslandData d, Quest q) {
        return d.finished || d.prestige > 0 || d.phase + 1 >= q.phaseRequired;
    }

    public boolean complete(IslandData d, Quest q) { return progress(d, q) >= q.amount; }

    /** Terminée, débloquée et pas encore réclamée. */
    public boolean ready(IslandData d, Quest q) { return unlocked(d, q) && !claimed(d, q) && complete(d, q); }

    /** Nombre de quêtes (histoire + jour) dont la récompense attend d'être réclamée. */
    public int readyCount(IslandData d) {
        int n = 0;
        for (Quest q : plugin.registry().quests.values()) if (ready(d, q)) n++;
        for (Quest q : daily()) if (ready(d, q)) n++;
        return n;
    }

    /** Ajoute de la progression à toutes les quêtes qui correspondent. */
    public void add(IslandData d, Quest.Type type, String value, long amount) {
        for (Quest q : plugin.registry().quests.values()) addOne(d, q, type, value, amount);
        for (Quest q : daily()) addOne(d, q, type, value, amount);
    }

    private void addOne(IslandData d, Quest q, Quest.Type type, String value, long amount) {
        if (q.type != type || !q.matches(value == null ? "" : value)) return;
        if (q.type == Quest.Type.ATTEINDRE_PHASE || q.type == Quest.Type.PRESTIGE) return;
        if (claimed(d, q) || !unlocked(d, q)) return;
        Map<String, Long> map = q.daily ? d.dailyProgress : d.questProgress;
        long before = map.getOrDefault(q.key, 0L);
        if (before >= q.amount) return;
        long after = Math.min(q.amount, before + amount);
        map.put(q.key, after);
        d.dirty = true;
        if (after >= q.amount) notifyDone(d, q);
    }

    /** Pour les quêtes calculées (phase, prestige) : prévenir quand elles deviennent réclamables. */
    public void checkComputed(IslandData d) {
        for (Quest q : plugin.registry().quests.values()) {
            if ((q.type == Quest.Type.ATTEINDRE_PHASE || q.type == Quest.Type.PRESTIGE)
                    && !claimed(d, q) && complete(d, q)) {
                String flag = "__notif_" + q.key;
                if (!d.questProgress.containsKey(flag)) {
                    d.questProgress.put(flag, 1L);
                    d.dirty = true;
                    notifyDone(d, q);
                }
            }
        }
    }

    private void notifyDone(IslandData d, Quest q) {
        for (Player p : plugin.engine().onlineMembers(d)) {
            String text = plugin.messages().prefix() + plugin.messages().get("quetes.terminee-clic", "&aQuête terminée : &f%quete%", "%quete%", q.name);
            Chat.withButton(p, text, plugin.messages().get("quetes.bouton", "&e&l[Réclamer]"),
                    plugin.messages().get("quetes.bouton-survol", "&7Clic pour ouvrir les quêtes"), q.daily ? "/ob quotidiennes" : "/ob quetes");
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
        }
    }

    /** À la connexion : rappelle les récompenses qui attendent (lien cliquable). */
    public void remind(Player p, IslandData d) {
        if (!plugin.getConfig().getBoolean("quetes.rappel-connexion", true)) return;
        int n = readyCount(d);
        if (n <= 0) return;
        String text = plugin.messages().prefix() + plugin.messages().get("quetes.rappel", "&eTu as &f%n% &equête(s) terminée(s) à réclamer !", "%n%", n);
        Chat.withButton(p, text, plugin.messages().get("quetes.bouton", "&e&l[Réclamer]"),
                plugin.messages().get("quetes.bouton-survol", "&7Clic pour ouvrir les quêtes"), "/ob quetes");
    }

    /** Réclame toutes les récompenses disponibles d'un coup. */
    public int claimAll(Player p, IslandData d) {
        int n = 0;
        for (Quest q : new ArrayList<>(plugin.registry().quests.values())) if (ready(d, q) && claim(p, d, q, true)) n++;
        for (Quest q : new ArrayList<>(daily())) if (ready(d, q) && claim(p, d, q, true)) n++;
        if (n == 0) plugin.messages().send(p, "quetes.rien-a-reclamer", "&7Aucune récompense à réclamer pour l'instant.");
        else {
            plugin.messages().send(p, "quetes.tout-reclame", "&a%n% récompense(s) réclamée(s) !", "%n%", n);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        }
        return n;
    }

    public boolean claim(Player p, IslandData d, Quest q) { return claim(p, d, q, false); }

    private boolean claim(Player p, IslandData d, Quest q, boolean quiet) {
        if (claimed(d, q)) { plugin.messages().send(p, "quetes.deja", "&cTu as déjà réclamé cette quête."); return false; }
        if (!unlocked(d, q)) { plugin.messages().send(p, "quetes.verrouillee", "&cCette quête se débloque en phase %phase%.", "%phase%", q.phaseRequired); return false; }
        if (!complete(d, q)) { plugin.messages().send(p, "quetes.pas-finie", "&cCette quête n'est pas encore terminée."); return false; }
        if (q.daily) d.dailyClaimed.add(q.key); else d.questsClaimed.add(q.key);
        d.dirty = true;
        q.rewards.give(p, 1.0);
        plugin.messages().send(p, "quetes.reclamee", "&aRécompense de &f%quete% &areçue !", "%quete%", q.name);
        if (!quiet) p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        if (plugin.getConfig().getBoolean("quetes.annonce-ile", true)) {
            for (Player m : plugin.engine().onlineMembers(d)) if (m != p)
                plugin.messages().send(m, "quetes.reclamee-ile", "&f%joueur% &7a réclamé la quête &f%quete%&7.", "%joueur%", p.getName(), "%quete%", q.name);
        }
        Bukkit.getPluginManager().callEvent(new fr.blocinfini.api.QuestClaimEvent(p, d.id, q.key));
        return true;
    }

    public void resetStory(IslandData d) {
        d.questProgress.clear();
        d.questsClaimed.clear();
        d.dirty = true;
    }
}
