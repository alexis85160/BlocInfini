package fr.blocinfini.hook;

import fr.blocinfini.BlocInfini;
import fr.blocinfini.data.IslandData;
import fr.blocinfini.model.Phase;
import fr.blocinfini.util.Text;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * %blocinfini_...% pour TAB, DeluxeMenus, ChatControl, etc.
 * Lecture seule : rien n'est créé ni posé ici (les placeholders peuvent être lus depuis un autre fil).
 */
public final class PapiExpansion extends PlaceholderExpansion {
    private final BlocInfini plugin;

    public PapiExpansion(BlocInfini plugin) { this.plugin = plugin; }

    @Override public @NotNull String getIdentifier() { return "blocinfini"; }
    @Override public @NotNull String getAuthor() { return "alexis85160"; }
    @Override public @NotNull String getVersion() { return plugin.getPluginMeta().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer op, @NotNull String params) {
        String p = params.toLowerCase();
        if (p.startsWith("top_")) {
            // top_<n>_nom | top_<n>_blocs | top_<n>_prestige | top_<n>_phase
            String[] parts = p.split("_");
            if (parts.length < 3) return "";
            int n;
            try { n = Integer.parseInt(parts[1]); } catch (Exception e) { return ""; }
            List<IslandData> top = plugin.store().top(n);
            if (top.size() < n) return parts[2].equals("nom") ? "-" : "0";
            IslandData d = top.get(n - 1);
            return switch (parts[2]) {
                case "nom" -> d.name;
                case "blocs" -> Text.num(d.totalBlocks);
                case "prestige" -> String.valueOf(d.prestige);
                case "phase" -> Text.color(plugin.engine().phase(d).name);
                default -> "";
            };
        }
        if (p.startsWith("booster_")) {
            try {
                return Text.num(plugin.boosters().mult(fr.blocinfini.game.Boosters.Type.valueOf(p.substring(8).toUpperCase())));
            } catch (Exception e) { return "1"; }
        }
        if (op == null) return "";
        java.util.UUID islandId = op instanceof Player pl ? plugin.islands().islandOf(pl) : plugin.islands().islandOf(op.getUniqueId());
        IslandData d = islandId == null ? null : plugin.store().get(islandId);
        if (p.equals("a_ile")) return islandId != null ? "oui" : "non";
        if (d == null) return switch (p) {
            case "phase", "phase_nom", "phase_brut", "ile", "prestige_romain", "rang" -> "-";
            case "gardien", "termine" -> "non";
            default -> "0";
        };
        Phase ph = plugin.engine().phase(d);
        double ratio = (double) d.blocksInPhase / ph.required;
        return switch (p) {
            case "phase", "phase_nom" -> Text.color(ph.name);
            case "phase_brut" -> Text.strip(ph.name);
            case "phase_numero" -> String.valueOf(ph.index + 1);
            case "phases_total" -> String.valueOf(plugin.registry().phases.size());
            case "blocs" -> Text.num(d.blocksInPhase);
            case "blocs_requis" -> Text.num(ph.required);
            case "blocs_restants" -> Text.num(Math.max(0, ph.required - d.blocksInPhase));
            case "blocs_total" -> Text.num(d.totalBlocks);
            case "blocs_total_brut" -> String.valueOf(d.totalBlocks);
            case "progression" -> Text.percent(ratio);
            case "barre" -> Text.bar(ratio, 20, "&a", "&8");
            case "prestige" -> String.valueOf(d.prestige);
            case "prestige_romain" -> d.prestige == 0 ? "-" : Text.roman(d.prestige);
            case "gardien" -> d.guardianActive ? "oui" : "non";
            case "termine" -> d.finished ? "oui" : "non";
            case "coffres" -> Text.num(d.chestsOpened);
            case "mobs" -> Text.num(d.mobsKilled);
            case "gardiens" -> Text.num(d.guardiansKilled);
            case "ile" -> d.name;
            case "rang" -> {
                int r = plugin.store().rank(d.id);
                yield r == 0 ? "-" : String.valueOf(r);
            }
            case "multiplicateur_argent" -> Text.num(plugin.engine().moneyMultiplier(d));
            case "contribution" -> Text.num(d.contribution(op.getUniqueId()));
            case "contribution_brut" -> String.valueOf(d.contribution(op.getUniqueId()));
            default -> null;
        };
    }
}
