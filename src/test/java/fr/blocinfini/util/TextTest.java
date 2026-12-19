package fr.blocinfini.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextTest {

    @Test
    void nombresAuFormatFrancais() {
        assertEquals("1 234 567", Text.num(1_234_567L));
        assertEquals("0", Text.num(0L));
        assertEquals("1,5", Text.num(1.5));
        assertEquals("2", Text.num(2.0));
        assertEquals("1 000,25", Text.num(1000.25));
    }

    @Test
    void chiffresRomains() {
        assertEquals("0", Text.roman(0));
        assertEquals("I", Text.roman(1));
        assertEquals("IV", Text.roman(4));
        assertEquals("IX", Text.roman(9));
        assertEquals("XIV", Text.roman(14));
        assertEquals("MMXXVI", Text.roman(2026));
    }

    @Test
    void durees() {
        assertEquals("0s", Text.duration(-5));
        assertEquals("59s", Text.duration(59));
        assertEquals("1min01", Text.duration(61));
        assertEquals("1h01", Text.duration(3661));
    }

    @Test
    void pourcentageBorne() {
        assertEquals("50%", Text.percent(0.5));
        assertEquals("100%", Text.percent(3.0));
        assertEquals("0%", Text.percent(-1));
    }

    @Test
    void barreDeProgression() {
        String bar = Text.strip(Text.bar(0.5, 10, "&a", "&8"));
        assertEquals(10, bar.length());
        assertEquals("||||||||||", bar);
        assertEquals(Text.bar(-1, 4, "&a", "&8"), Text.bar(0, 4, "&a", "&8"));
        assertEquals(Text.bar(2, 4, "&a", "&8"), Text.bar(1, 4, "&a", "&8"));
    }

    @Test
    void remplacements() {
        assertEquals("Bonjour Alex, tu as 3 blocs", Text.replace("Bonjour %j%, tu as %n% blocs", "%j%", "Alex", "%n%", 3));
        assertEquals("", Text.replace((String) null, "%a%", "b"));
    }

    @Test
    void couleursHexEtClassiques() {
        assertEquals("§aVert", Text.color("&aVert"));
        assertEquals("§x§f§f§0§0§0§0Rouge", Text.color("&#ff0000Rouge"));
        assertEquals("Rouge", Text.strip("&#ff0000Rouge"));
        assertEquals("", Text.color((String) null));
    }
}
