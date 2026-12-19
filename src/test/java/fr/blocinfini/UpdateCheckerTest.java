package fr.blocinfini;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UpdateCheckerTest {

    @Test
    void comparaisonDeVersions() {
        assertTrue(UpdateChecker.compare("1.1.0", "1.0.0") > 0);
        assertTrue(UpdateChecker.compare("1.0.9", "1.1.0") < 0);
        assertTrue(UpdateChecker.compare("1.10.0", "1.9.3") > 0);
        assertEquals(0, UpdateChecker.compare("1.1", "1.1.0"));
        assertEquals(0, UpdateChecker.compare("1.1.0", "1.1.0"));
        assertTrue(UpdateChecker.compare("2.0.0-beta", "1.9.9") > 0);
    }
}
