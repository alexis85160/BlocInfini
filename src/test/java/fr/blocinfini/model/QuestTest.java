package fr.blocinfini.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestTest {

    private static Quest quest(String target) {
        Quest q = new Quest();
        q.target = target;
        return q;
    }

    @Test
    void sansCibleToutCompte() {
        assertTrue(quest(null).matches("STONE"));
        assertTrue(quest("").matches("STONE"));
        assertTrue(quest("*").matches("ZOMBIE"));
    }

    @Test
    void listeDeCibles() {
        Quest q = quest("COAL_ORE, iron_ore,DIAMOND_ORE");
        assertTrue(q.matches("COAL_ORE"));
        assertTrue(q.matches("IRON_ORE"));
        assertTrue(q.matches("diamond_ore"));
        assertFalse(q.matches("STONE"));
        assertFalse(q.matches(""));
    }
}
