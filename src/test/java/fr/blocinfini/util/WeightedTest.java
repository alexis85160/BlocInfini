package fr.blocinfini.util;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WeightedTest {

    @Test
    void videRenvoieNull() {
        assertNull(new Weighted<String>().pick());
    }

    @Test
    void poidsNulsOuNegatifsIgnores() {
        Weighted<String> w = new Weighted<>();
        w.add("a", 0);
        w.add("b", -3);
        w.add("c", 2);
        assertEquals(1, w.size());
        assertEquals(2.0, w.total());
        for (int i = 0; i < 100; i++) assertEquals("c", w.pick());
    }

    @Test
    void tirageSelonLesPoids() {
        Weighted<String> w = new Weighted<>();
        w.add("rare", 1);
        w.add("commun", 9);
        Map<String, Integer> n = new HashMap<>();
        for (int i = 0; i < 20_000; i++) n.merge(w.pick(), 1, Integer::sum);
        double rare = n.getOrDefault("rare", 0) / 20_000.0;
        assertTrue(rare > 0.07 && rare < 0.13, "proportion du rare : " + rare);
    }
}
