package fr.blocinfini.model;

import org.bukkit.Material;

import java.util.List;

public final class Quest {
    public enum Type { CASSER_BLOCS, CASSER_BLOC, TUER_MOBS, TUER_MOB, OUVRIR_COFFRES, OUVRIR_COFFRE, VAINCRE_GARDIENS, ATTEINDRE_PHASE, GAGNER_ARGENT, PRESTIGE }

    public String key;
    public String name;
    public Material icon;
    public List<String> description;
    public Type type;
    public String target; // matériau, type de mob, table de coffre...
    public long amount;
    public int phaseRequired; // numéro de phase (1 = première)
    public Rewards rewards;
    public boolean daily;
    public int order;

    public boolean matches(String value) {
        if (target == null || target.isEmpty() || target.equals("*")) return true;
        for (String t : target.split(",")) if (t.trim().equalsIgnoreCase(value)) return true;
        return false;
    }
}
