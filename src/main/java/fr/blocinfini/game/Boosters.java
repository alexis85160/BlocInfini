package fr.blocinfini.game;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Boosters globaux (argent, coffres, XP, butin, mobs) lancés par un admin ou par les événements automatiques. */
public final class Boosters {
    public enum Type {
        ARGENT("&6Argent"), COFFRE("&eCoffres"), XP("&aExpérience"), BUTIN("&bButin double"), BLOCS("&dProgression");
        public final String label;
        Type(String l) { label = l; }
    }

    public record Active(Type type, double mult, long end, String name) {}

    private final BlocInfini plugin;
    private final Map<Type, Active> active = new EnumMap<>(Type.class);
    private final Map<Type, BossBar> bars = new EnumMap<>(Type.class);
    private long nextAuto;

    public Boosters(BlocInfini plugin) {
        this.plugin = plugin;
        scheduleNextAuto();
    }

    private void scheduleNextAuto() {
        int min = Math.max(5, plugin.getConfig().getInt("evenements.intervalle-minutes", 90));
        nextAuto = System.currentTimeMillis() + min * 60_000L;
    }

    public double mult(Type t) {
        Active a = active.get(t);
        if (a == null) return 1.0;
        if (a.end() < System.currentTimeMillis()) return 1.0;
        return a.mult();
    }

    public Collection<Active> active() { return active.values(); }

    public void start(Type t, double mult, int minutes, String name) {
        long end = System.currentTimeMillis() + minutes * 60_000L;
        String n = name == null ? t.label : name;
        active.put(t, new Active(t, mult, end, n));
        plugin.messages().broadcast("booster.debut", "&e⚡ Booster %nom% &ex%multi% &7pendant &f%duree% &7! Profitez-en !",
                "%nom%", Text.color(n), "%multi%", Text.num(mult), "%duree%", Text.duration(minutes * 60L));
        BossBar bar = bars.computeIfAbsent(t, k -> Bukkit.createBossBar("", BarColor.YELLOW, BarStyle.SOLID));
        for (Player p : Bukkit.getOnlinePlayers()) bar.addPlayer(p);
        tick();
    }

    public void stop(Type t) {
        active.remove(t);
        BossBar b = bars.remove(t);
        if (b != null) b.removeAll();
    }

    public void stopAll() {
        for (Type t : new ArrayList<>(active.keySet())) stop(t);
    }

    public void onJoin(Player p) {
        for (BossBar b : bars.values()) b.addPlayer(p);
    }

    /** Appelé chaque seconde. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (Type t : new ArrayList<>(active.keySet())) {
            Active a = active.get(t);
            if (a.end() <= now) {
                stop(t);
                plugin.messages().broadcast("booster.fin", "&7Le booster %nom% &7est terminé.", "%nom%", Text.color(a.name()));
                continue;
            }
            BossBar b = bars.get(t);
            if (b == null) continue;
            if (!plugin.getConfig().getBoolean("evenements.barre-boss", true)) { b.setVisible(false); continue; }
            long left = (a.end() - now) / 1000;
            b.setTitle(Text.color(plugin.messages().raw("booster.barre", "&e⚡ %nom% &ex%multi% &8| &f%duree%")
                    .replace("%nom%", a.name()).replace("%multi%", Text.num(a.mult())).replace("%duree%", Text.duration(left))));
            b.setProgress(Math.max(0, Math.min(1, left / Math.max(1.0, plugin.getConfig().getInt("evenements.duree-reference-minutes", 30) * 60.0))));
        }
        // événements automatiques
        ConfigurationSection ev = plugin.getConfig().getConfigurationSection("evenements");
        if (ev != null && ev.getBoolean("automatique", true) && now >= nextAuto) {
            scheduleNextAuto();
            int minPlayers = ev.getInt("joueurs-minimum", 2);
            if (Bukkit.getOnlinePlayers().size() >= minPlayers) startRandom(ev.getConfigurationSection("liste"));
        }
    }

    private void startRandom(ConfigurationSection list) {
        if (list == null) return;
        List<String> keys = new ArrayList<>(list.getKeys(false));
        if (keys.isEmpty()) return;
        double total = 0;
        for (String k : keys) total += list.getDouble(k + ".poids", 1);
        double r = ThreadLocalRandom.current().nextDouble(total);
        for (String k : keys) {
            r -= list.getDouble(k + ".poids", 1);
            if (r < 0) {
                ConfigurationSection s = list.getConfigurationSection(k);
                try {
                    Type t = Type.valueOf(s.getString("type", "ARGENT").toUpperCase(Locale.ROOT));
                    start(t, s.getDouble("multiplicateur", 2), s.getInt("duree-minutes", 15), s.getString("nom"));
                } catch (Exception e) {
                    plugin.getLogger().warning("Événement automatique invalide : " + k);
                }
                return;
            }
        }
    }
}
