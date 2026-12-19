package fr.blocinfini.model;

import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;

import java.util.List;
import java.util.Map;

public final class Guardian {
    public boolean enabled;
    public EntityType type;
    public String name;
    public double health;
    public double damage;
    public double speed;
    public double armor;
    public Map<EquipmentSlot, String> equipment;
    public List<PotionEffect> effects;
    public List<EntityType> minions; // renforts invoqués pendant le combat
    public int minionEverySeconds;
    public Rewards rewards = Rewards.NONE;
    public String chest; // table de coffre offerte à la mort
    public String barColor;
}
