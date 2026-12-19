package fr.blocinfini.data;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IslandDataTest {

    @Test
    void sauvegardePuisChargementIdentiques() throws Exception {
        UUID id = UUID.randomUUID(), owner = UUID.randomUUID(), member = UUID.randomUUID();
        IslandData d = new IslandData(id);
        d.name = "skito_tv";
        d.owner = owner;
        d.world = "SuperiorWorld"; d.x = 600; d.y = 99; d.z = -12; d.hasBlock = true; d.supportBarrier = true;
        d.phase = 6; d.phaseKey = "jungle"; d.blocksInPhase = 42; d.totalBlocks = 549;
        d.finished = false; d.prestige = 2; d.cycles = 1;
        d.guardianActive = true; d.guardianEntity = UUID.randomUUID();
        d.chestsOpened = 17; d.mobsKilled = 10; d.guardiansKilled = 6; d.moneyEarned = 1008.5;
        d.upgrades.put("aimant", 1);
        d.questProgress.put("mineur", 120L);
        d.questsClaimed.add("premiers-pas");
        d.dailyDate = "2026-12-19";
        d.dailyProgress.put("jour-blocs", 30L);
        d.dailyClaimed.add("jour-coffres");
        d.milestones.add(1000);
        d.contributions.put(owner, 500L);
        d.contributions.put(member, 49L);

        YamlConfiguration y = new YamlConfiguration();
        d.save(y);
        YamlConfiguration back = new YamlConfiguration();
        back.loadFromString(y.saveToString());
        IslandData l = IslandData.load(id, back);

        assertEquals(IslandData.FORMAT, back.getInt("version"));
        assertEquals("skito_tv", l.name);
        assertEquals(owner, l.owner);
        assertEquals("SuperiorWorld", l.world);
        assertEquals(600, l.x); assertEquals(99, l.y); assertEquals(-12, l.z);
        assertTrue(l.hasBlock); assertTrue(l.supportBarrier);
        assertEquals(6, l.phase); assertEquals("jungle", l.phaseKey);
        assertEquals(42, l.blocksInPhase); assertEquals(549, l.totalBlocks);
        assertEquals(2, l.prestige); assertEquals(1, l.cycles);
        assertTrue(l.guardianActive); assertEquals(d.guardianEntity, l.guardianEntity);
        assertEquals(17, l.chestsOpened); assertEquals(10, l.mobsKilled); assertEquals(6, l.guardiansKilled);
        assertEquals(1008.5, l.moneyEarned);
        assertEquals(1, l.upgrade("aimant"));
        assertEquals(120L, l.questProgress.get("mineur"));
        assertTrue(l.questsClaimed.contains("premiers-pas"));
        assertEquals("2026-12-19", l.dailyDate);
        assertEquals(30L, l.dailyProgress.get("jour-blocs"));
        assertTrue(l.dailyClaimed.contains("jour-coffres"));
        assertTrue(l.milestones.contains(1000));
        assertEquals(500L, l.contribution(owner));
        assertEquals(member, l.topContributors(2).get(1).getKey());
        assertEquals(d.score(), l.score());
    }

    @Test
    void ancienFormatSansNouveauxChamps() throws Exception {
        // fichier écrit par la version 1.0.0 : pas de version, de phase-cle ni de contributions
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("nom: ancienne\nphase: 3\nblocs-phase: 10\nblocs-total: 900\nbloc:\n  monde: w\n  x: 1\n  y: 2\n  z: 3\n");
        IslandData l = IslandData.load(UUID.randomUUID(), y);
        assertEquals(3, l.phase);
        assertNull(l.phaseKey);
        assertTrue(l.contributions.isEmpty());
        assertTrue(l.hasBlock);
        assertFalse(l.supportBarrier);
        assertEquals("w;1;2;3", l.key());
    }

    @Test
    void phaseNegativeRameneeAZero() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("phase: -4\n");
        assertEquals(0, IslandData.load(UUID.randomUUID(), y).phase);
    }
}
