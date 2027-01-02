package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StandardScenarioRegistrationTest {
    @TempDir Path directory;

    @Test
    void rejectsUnknownLeavesAndReportsTheChosenScenario() {
        assertFalse(StandardAe2Scenario.supports("unknown"));
        var error =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new StandardAe2Scenario("unknown", "world", directory, false));
        assertEquals("Unknown standard leaf: unknown", error.getMessage());
        for (var leaf : StandardAe2Scenario.CHECKS.keySet()) {
            assertTrue(StandardAe2Scenario.supports(leaf));
            var scenario = new StandardAe2Scenario(leaf, "world", directory, false);
            if (leaf.equals("compact-hover-numbers"))
                assertEquals("compact-hover=0:PREPARE", scenario.checkpoint());
            else assertTrue(scenario.checkpoint().startsWith("phase=PREPARE "), leaf);
            assertFalse(scenario.reconnectRequested(), leaf);
        }
    }
}
