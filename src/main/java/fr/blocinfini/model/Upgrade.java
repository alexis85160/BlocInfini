package fr.blocinfini.model;

import org.bukkit.Material;

import java.util.List;

public final class Upgrade {
    public enum Effect { CHANCE_COFFRE, DOUBLE_BUTIN, ARGENT, EXPERIENCE, COFFRE_RARE, AIMANT, CHANCE_MOB, BLOC_SPECIAL }

    public record Level(double price, double value, int phaseRequired, int prestigeRequired) {}

    public String key;
    public String name;
    public Material icon;
    public List<String> description;
    public Effect effect;
    public List<Level> levels;
    public int slot = -1;

    public int max() { return levels.size(); }
    public double value(int level) { return level <= 0 ? 0 : levels.get(Math.min(level, levels.size()) - 1).value(); }
}
