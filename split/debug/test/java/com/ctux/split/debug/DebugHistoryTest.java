package com.ctux.split.debug;

import static org.junit.jupiter.api.Assertions.*;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugEvent.Kind;
import com.ctux.ae2craftingtime.core.DebugEvent.Outcome;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DebugHistoryTest {
    private static final String TOKEN = "a".repeat(32);

    private static DebugEvent action(Kind kind, Outcome outcome, String resource) {
        return DebugEvent.of(DebugEvent.Side.SERVER, DebugEvent.Module.TIME, kind, null, resource, outcome);
    }

    @Test void usesTheCauseAndStopsAtTheFirstNonPlatformFrame() {
        var cause = new IllegalStateException("private");
        var wrapper = new RuntimeException(cause);
        cause.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("java.util.List", "get", null, 0),
                new StackTraceElement("other.Mod", "run", null, 0),
                new StackTraceElement("com.ctux.split.core.Wrapper", "call", null, 0) });
        assertEquals("other_mod (external)", DebugHistory.crashOrigin(wrapper, f -> "other_mod"));
        assertEquals("unknown", DebugHistory.crashOrigin(wrapper, f -> "secret/path"));
        assertEquals("unknown", DebugHistory.crashOrigin(wrapper, f -> null));
        for (String id : List.of("ae2craftingcore", "ae2craftingtime", "ae2craftingdebug",
                "ae2craftingguide", "ae2issuesmonitor"))
            assertEquals(id + " (ours)", DebugHistory.crashOrigin(wrapper, f -> id));
        cause.setStackTrace(new StackTraceElement[0]);
        assertEquals("unknown", DebugHistory.crashOrigin(wrapper, f -> fail()));
        cause.initCause(wrapper);
        assertEquals("unknown", DebugHistory.crashOrigin(cause, f -> fail()));
    }

    @Test void classifiesOnlyKnownPackages() {
        Map.of("com.ctux.split.time.internal.", "ae2craftingtime (ours)",
                "com.ctux.split.core.", "ae2craftingcore (ours)",
                "com.ctux.split.guide.", "ae2craftingguide (ours)",
                "com.ctux.monitor.", "ae2issuesmonitor (ours)",
                "com.ctux.split.monitor.", "ae2issuesmonitor (ours)",
                "com.ctux.split.debug.", "ae2craftingdebug (ours)",
                "com.ctux.ae2craftingtime.", "Core or Time (ours)",
                "appeng.", "ae2 (external)", "net.minecraft.", "minecraft (external)",
                "com.ctux.another.", "unknown").forEach((prefix, expected) ->
                assertEquals(expected, DebugHistory.exceptionOrigin(List.of("jdk.X", "sun.Y", prefix + "X.run"))));
        assertEquals("unknown", DebugHistory.exceptionOrigin(List.of("third_party", "appeng.X")));
    }

    @Test void recordsOnlyThePrecedingActionsEvenWhenTheWorkerIsBehind(@TempDir Path dir) throws Exception {
        try (var writer = new DebugWriter(dir, DebugLimits.DEFAULT, DebugEvent.Side.SERVER, TOKEN, fail -> fail(fail))) {
            for (var kind : List.of(Kind.STARTUP, Kind.CAPABILITY, Kind.INTEGRATION_SELECTED, Kind.SESSION_CLOSED))
                assertTrue(writer.submit(action(kind, Outcome.AVAILABLE, null)));
            assertEquals("none recorded", writer.actions());
            for (int i = 0; i < 5; i++)
                assertTrue(writer.submit(action(Kind.REQUEST_SENT, Outcome.STARTED, "ae2:item_" + i)));
            var failure = new IllegalArgumentException("secret");
            failure.setStackTrace(new StackTraceElement[] {
                    new StackTraceElement("appeng.Example", "run", "private/path", 1) });
            assertTrue(writer.submit(DebugEvent.failure(DebugEvent.Side.SERVER, DebugEvent.Module.TIME, failure)));
            assertTrue(writer.submit(action(Kind.SYNC_FAILED, Outcome.STALE, null)));
            assertTrue(writer.actions().endsWith("time exception failed -> time sync failed stale"));
        }
        try (var files = Files.list(dir)) {
            var lines = Files.readAllLines(files.filter(f -> f.toString().endsWith(".jsonl")).findFirst().orElseThrow());
            assertFalse(lines.get(8).contains("recentActions"));
            var error = lines.get(9);
            assertTrue(error.contains("\"likelyOrigin\":\"ae2 (external)\""));
            assertTrue(error.contains("item_1) -> time request sent started (ae2:item_2)"));
            assertTrue(error.contains("item_4)"));
            for (String excluded : List.of("secret", "private", "item_0", "sync failed"))
                assertFalse(error.contains(excluded));
            assertTrue(lines.get(10).contains("\"likelyOrigin\":\"unknown\""));
        }
    }

    @Test void handlesUnexpectedStatesWithinTheRecordLimit() {
        for (var kind : List.of(Kind.INCIDENT_OPENED, Kind.SYNC_FAILED, Kind.MONITOR_UNAVAILABLE,
                Kind.GUIDE_MISSING, Kind.GUIDE_NAVIGATION_FAILED, Kind.INTEGRATION_INCOMPATIBLE))
            assertTrue(DebugHistory.unexpected(action(kind, Outcome.MISSING, null)));
        assertTrue(DebugHistory.unexpected(action(Kind.ESTIMATE, Outcome.STALLED, null)));
        var event = new DebugEvent(DebugEvent.Side.CLIENT, DebugEvent.Module.MONITOR, Kind.EXCEPTION,
                null, null, Outcome.FAILED, 0, "java." + "a".repeat(91),
                Collections.nCopies(4, "java." + "a".repeat(123)));
        var before = action(Kind.INTEGRATION_INCOMPATIBLE, Outcome.COMPLETED, "ae:" + "a".repeat(93));
        assertTrue(DebugLogCodec.encode(event, TOKEN, TOKEN, Long.MAX_VALUE, Instant.MAX,
                Collections.nCopies(4, before)).length() <= DebugLogCodec.MAX_RECORD_BYTES);
    }
}
