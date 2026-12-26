package com.ctux.split.debug.driver;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class DebugGraphSpecTest {
    @Test
    void m10PairsHaveExactOptionalModulesAndDiagnosticSides() {
        var expected = Map.of(
                "time", new DebugGraphSpec(true, false, false, false, false, false, false),
                "time-guide", new DebugGraphSpec(true, true, false, false, false, false, false),
                "time-monitor", new DebugGraphSpec(true, false, true, false, false, false, false),
                "time-debug", new DebugGraphSpec(true, false, false, true, true, true, true),
                "guide-debug", new DebugGraphSpec(false, true, false, true, true, true, true),
                "monitor-debug", new DebugGraphSpec(false, false, true, true, true, true, true));
        expected.forEach((name, graph) -> assertEquals(graph, DebugGraphSpec.forCase(name)));
        assertTrue(DebugGraphSpec.forCase("time-debug").correlateTime());
        assertFalse(DebugGraphSpec.forCase("guide-debug").correlateTime());
        assertFalse(DebugGraphSpec.forCase("monitor-debug").correlateTime());
    }

    @Test
    void existingM9GraphsAndUnknownNameRemainBounded() {
        for (var name : new String[] {"debug", "full", "removed", "client", "server",
                "rotate", "failed", "core"}) assertNotNull(DebugGraphSpec.forCase(name));
        assertThrows(IllegalArgumentException.class, () -> DebugGraphSpec.forCase("full-extra"));
    }
}
