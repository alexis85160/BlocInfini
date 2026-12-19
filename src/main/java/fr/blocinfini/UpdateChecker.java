package fr.blocinfini;

import fr.blocinfini.util.Log;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Regarde (sans bloquer le serveur) si une version plus récente est publiée sur GitHub. */
public final class UpdateChecker implements Listener {

    public static final String REPO = "alexis85160/BlocInfini";
    public static final String URL = "https://github.com/" + REPO + "/releases/latest";
    private static final Pattern TAG = Pattern.compile("\"tag_name\"\\s*:\\s*\"v?([^\"]+)\"");

    private final BlocInfini plugin;
    private volatile String latest;
    private volatile boolean checked, noRelease;

    public UpdateChecker(BlocInfini plugin) { this.plugin = plugin; }

    private boolean enabled() { return plugin.getConfig().getBoolean("verifier-mises-a-jour", true); }

    public String current() { return plugin.getPluginMeta().getVersion(); }

    /** Version plus récente que celle installée, ou null. */
    public String newer() {
        String l = latest;
        return l != null && compare(l, current()) > 0 ? l : null;
    }

    /** Texte pour /oba version. */
    public String status() {
        if (!enabled()) return "vérification désactivée";
        if (!checked) return "vérification en cours";
        if (latest == null) return noRelease ? "aucune version publiée sur GitHub" : "GitHub injoignable";
        String n = newer();
        return n == null ? "à jour" : "nouvelle version " + n + " disponible";
    }

    public void check() {
        if (!enabled()) return;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
                HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create("https://api.github.com/repos/" + REPO + "/releases/latest"))
                        .timeout(Duration.ofSeconds(10)).header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "BlocInfini-update-checker").GET().build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() == 404) { noRelease = true; return; }
                if (r.statusCode() != 200) return;
                Matcher m = TAG.matcher(r.body());
                if (!m.find()) return;
                latest = m.group(1).trim();
                String n = newer();
                if (n != null) Log.warn("Nouvelle version de Bloc Infini disponible : " + n + " (installée : " + current() + ") -> " + URL);
            } catch (Exception ignored) {
                // pas d'internet ou GitHub indisponible : on réessaiera au prochain démarrage
            } finally {
                checked = true;
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        String n = newer();
        if (n == null || !enabled() || !p.hasPermission("blocinfini.admin")) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) plugin.messages().send(p, "mise-a-jour",
                    "&eNouvelle version de Bloc Infini : &f%version% &7(installée : %actuelle%) &8» &b%lien%",
                    "%version%", n, "%actuelle%", current(), "%lien%", URL);
        }, 80L);
    }

    /** Compare deux versions "1.2.3" (les parties non numériques valent 0). */
    public static int compare(String a, String b) {
        String[] x = a.split("[.\\-]"), y = b.split("[.\\-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    private static int num(String s) {
        try { return Integer.parseInt(s.replaceAll("\\D", "")); }
        catch (NumberFormatException e) { return 0; }
    }
}
