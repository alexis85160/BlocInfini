package fr.blocinfini.model;

import fr.blocinfini.util.Weighted;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.entity.EntityType;

import java.util.List;

public final class Phase {
    public String key;
    public int order;
    public String name;
    public List<String> description;
    public Material icon;
    public long required;
    public Biome biome;
    public Weighted<String> blocks = new Weighted<>();
    public double chestChance;
    public Weighted<String> chestTables = new Weighted<>();
    public double mobChance;
    public Weighted<EntityType> mobs = new Weighted<>();
    public double moneyPerBlock = -1;
    public int xpPerBlock = -1;
    public String sealBlock = "BEDROCK";
    public Guardian guardian;
    public Rewards completeRewards = Rewards.NONE;
    public List<String> enterMessage;
    public String color = "&f";
    public int index; // position 0..n-1 après tri

    public String display() { return name; }
}
