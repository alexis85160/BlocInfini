package fr.blocinfini.model;

import fr.blocinfini.util.Weighted;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;

public final class LootTable {
    public String key;
    public String name;
    public int rank;
    public Material container = Material.CHEST;
    public int minItems, maxItems;
    public Weighted<ItemSpec> items = new Weighted<>();
    public boolean announce;
    public Particle particle;
    public Sound sound;
    public double money;
}
