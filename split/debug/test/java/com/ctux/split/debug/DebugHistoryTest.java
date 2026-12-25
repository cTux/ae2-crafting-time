package com.ctux.split.debug;

import static org.junit.jupiter.api.Assertions.*;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.split.debug.CraftingTrail.Action;
import com.ctux.split.debug.CraftingTrail.Screen;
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
            for (int i = 0; i < 25; i++)
                assertTrue(writer.submit(action(Kind.REQUEST_SENT, Outcome.STARTED, "ae2:item_" + i)));
            var failure = new IllegalArgumentException("secret");
            failure.setStackTrace(new StackTraceElement[] {
                    new StackTraceElement("appeng.Example", "run", "private/path", 1) });
            assertTrue(writer.submit(DebugEvent.failure(DebugEvent.Side.SERVER, DebugEvent.Module.TIME, failure)));
            assertTrue(writer.submit(action(Kind.SYNC_FAILED, Outcome.STALE, null)));
            assertTrue(writer.actions().contains("time exception failed -> -"));
            assertTrue(writer.actions().endsWith("ms time sync failed stale"));
        }
        try (var files = Files.list(dir)) {
            var lines = Files.readAllLines(files.filter(f -> f.toString().endsWith(".jsonl")).findFirst().orElseThrow());
            assertFalse(lines.get(28).contains("recentActions"));
            var error = lines.get(29);
            assertTrue(error.contains("\"likelyOrigin\":\"ae2 (external)\""));
            assertTrue(error.contains("... -> -"));
            assertTrue(error.contains("ms time request sent started (ae2:item_23) -> -"));
            assertTrue(error.contains("item_24)"));
            for (String excluded : List.of("secret", "private", "item_0", "sync failed"))
                assertFalse(error.contains(excluded));
            assertTrue(lines.get(30).contains("\"likelyOrigin\":\"unknown\""));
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
        assertTrue(DebugLogCodec.encode(new DebugHistory.Entry(Long.MAX_VALUE, event, null),
                TOKEN, TOKEN, Long.MAX_VALUE, Instant.MAX,
                Collections.nCopies(24, new DebugHistory.Entry(0, before, null))).length() <= DebugLogCodec.MAX_RECORD_BYTES);
    }

    @Test void timesAreRelativeToTheIncidentAndHistoryEvictsOnlyTheOldest() {
        var history = new DebugHistory();
        assertEquals("none recorded", DebugHistory.actions(history.snapshot(), 0, 100));
        for (int i = 0; i < 25; i++) {
            var event = action(Kind.REQUEST_SENT, Outcome.ACCEPTED, "ae2:item_" + i);
            history.remember(new DebugHistory.Entry(i * 1_000_000L, event, null));
        }
        var entries = history.snapshot();
        assertEquals(24, entries.size());
        String text = DebugHistory.actions(entries, 25_000_000L, 8192);
        assertTrue(text.startsWith("-24ms time request sent accepted (ae2:item_1)"));
        assertTrue(text.endsWith("-1ms time request sent accepted (ae2:item_24)"));
        assertFalse(text.contains("item_0)"));
    }

    @Test void tracksOnlySafeSelectionAndOneEnabledCheckPerScreen() {
        var steps = new java.util.ArrayList<CraftingTrail.Step>();
        var trail = new CraftingTrail(steps::add);
        trail.change(Screen.AMOUNT);
        trail.select("minecraft:smooth_stone");
        trail.confirm("minecraft:smooth_stone", 2_000_000);
        trail.change(Screen.CONFIRMATION);
        trail.feature(OptionFeature.PLAN_ROWS);
        trail.feature(OptionFeature.PLAN_ROWS);
        trail.request(Action.SUBMIT_REQUESTED);
        trail.change(Screen.STATUS);
        trail.feature(OptionFeature.STATUS_TOTAL);
        trail.request(Action.CANCEL_REQUESTED);
        trail.change(null);
        trail.feature(OptionFeature.PLAN_ROWS);
        assertEquals(List.of("screen opened amount", "item selected minecraft:smooth_stone",
                "amount confirmed minecraft:smooth_stone x2000000", "screen closed amount",
                "screen opened confirmation", "feature enabled confirmation planRows", "submit requested",
                "screen closed confirmation", "screen opened status", "feature enabled status statusTotal",
                "cancel requested", "screen closed status"), steps.stream().map(CraftingTrail.Step::description).toList());
        trail.change(Screen.CPU);
        trail.feature(OptionFeature.STATUS_TOTAL);
        assertEquals("feature enabled cpu statusTotal", steps.get(steps.size() - 1).description());
        trail.change(Screen.AMOUNT);
        trail.confirm("private/path", -1);
        assertEquals("amount confirmed", steps.get(steps.size() - 1).description());
    }

    @Test void pollingDoesNotBuryThePlanOrMutateAnEarlierSnapshot(@TempDir Path dir) throws Exception {
        try (var writer = new DebugWriter(dir, DebugLimits.DEFAULT, DebugEvent.Side.CLIENT, TOKEN, fail -> fail(fail))) {
            var trail = writer.trail;
            trail.confirm(null, 1);
            trail.confirm(null, 2);
            trail.confirm(null, 2);
            trail.change(Screen.CONFIRMATION);
            trail.feature(OptionFeature.PLAN_ROWS);
            writer.submit(DebugEvent.failure(DebugEvent.Side.CLIENT, DebugEvent.Module.CORE, new Exception()));
            trail.feature(OptionFeature.PLAN_TOTAL);
            trail.request(Action.SUBMIT_REQUESTED);
            trail.change(Screen.STATUS);
            trail.feature(OptionFeature.STATUS_ROWS);
            for (int i = 0; i < 30; i++) {
                for (var kind : List.of(Kind.REQUEST_SENT, Kind.REPLY_RECEIVED))
                    writer.submit(DebugEvent.of(DebugEvent.Side.CLIENT, DebugEvent.Module.TIME,
                            kind, null, "ae2craftingtime:rows", Outcome.ACCEPTED));
            }
            writer.submit(DebugEvent.of(DebugEvent.Side.CLIENT, DebugEvent.Module.CORE,
                    Kind.REQUEST_SENT, null, null, Outcome.ACCEPTED));
            writer.submit(DebugEvent.of(DebugEvent.Side.CLIENT, DebugEvent.Module.TIME,
                    Kind.REPLY_RECEIVED, null, null, Outcome.STALE));
            var text = writer.actions();
            assertTrue(text.contains("amount confirmed x1"));
            assertTrue(text.contains("amount confirmed x2"));
            assertEquals(text.indexOf("amount confirmed x2"), text.lastIndexOf("amount confirmed x2"));
            assertTrue(text.contains("feature enabled confirmation planRows planTotal"));
            assertTrue(text.contains("submit requested"));
            assertTrue(text.contains("feature enabled status statusRows"));
            assertTrue(text.contains("core request sent accepted"));
            assertTrue(text.contains("time reply received stale"));
        }
        try (var files = Files.list(dir)) {
            var lines = Files.readAllLines(files.filter(f -> f.toString().endsWith(".jsonl")).findFirst().orElseThrow());
            assertEquals(73, lines.size());
            assertEquals(60, lines.stream().filter(line -> line.contains("ae2craftingtime:rows")).count());
            assertTrue(lines.get(5).contains("planRows"));
            assertFalse(lines.get(5).contains("planTotal"));
        }
    }

    @Test void savesStructuredActionsAndTheFailureSnapshot(@TempDir Path dir) throws Exception {
        try (var writer = new DebugWriter(dir, DebugLimits.DEFAULT, DebugEvent.Side.CLIENT, TOKEN, fail -> fail(fail))) {
            writer.trail.change(Screen.AMOUNT);
            writer.trail.confirm("minecraft:stone", Integer.MAX_VALUE);
            writer.trail.change(Screen.CONFIRMATION);
            writer.trail.feature(OptionFeature.PLAN_TOTAL);
            writer.trail.request(Action.PLAN_BACK);
            writer.submit(DebugEvent.failure(DebugEvent.Side.CLIENT, DebugEvent.Module.CORE, new Exception()));
        }
        try (var files = Files.list(dir)) {
            var lines = Files.readAllLines(files.filter(f -> f.toString().endsWith(".jsonl")).findFirst().orElseThrow());
            assertTrue(lines.get(0).contains("\"screen\":\"amount\""));
            assertTrue(lines.get(2).contains("\"action\":\"amount_confirmed\",\"quantity\":2147483647"));
            assertTrue(lines.get(5).contains("\"feature\":\"planTotal\""));
            assertTrue(lines.get(7).contains("amount confirmed minecraft:stone x2147483647"));
            assertTrue(lines.get(7).contains("plan back"));
        }
    }
}
