package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DebugEventTest {
    private static final String TOKEN = "0123456789abcdef0123456789abcdef";

    @Test void everyEventEnforcesItsTypedFieldContract() {
        var jobs = java.util.Set.of(DebugEvent.Kind.JOB_STARTED, DebugEvent.Kind.JOB_FINISHED,
                DebugEvent.Kind.JOB_CANCELLED, DebugEvent.Kind.OUTPUT_ACCEPTED);
        var correlated = java.util.EnumSet.copyOf(jobs);
        correlated.addAll(java.util.Set.of(DebugEvent.Kind.ESTIMATE, DebugEvent.Kind.INCIDENT_OPENED,
                DebugEvent.Kind.INCIDENT_RESOLVED, DebugEvent.Kind.SUSPENSION,
                DebugEvent.Kind.REQUEST_SENT, DebugEvent.Kind.REPLY_RECEIVED,
                DebugEvent.Kind.REQUEST_STALE, DebugEvent.Kind.DISPLAY, DebugEvent.Kind.NOTIFICATION,
                DebugEvent.Kind.CONTROL, DebugEvent.Kind.SYNC_FAILED, DebugEvent.Kind.MONITOR_HIGHLIGHT));
        var counted = java.util.Set.of(DebugEvent.Kind.DROPPED, DebugEvent.Kind.MONITOR_PAGE,
                DebugEvent.Kind.REPLY_RECEIVED, DebugEvent.Kind.ESTIMATE);
        var noResource = java.util.Set.of(DebugEvent.Kind.DROPPED, DebugEvent.Kind.SESSION_CLOSED,
                DebugEvent.Kind.WRITER_DISABLED, DebugEvent.Kind.EXCEPTION);
        for (var kind : DebugEvent.Kind.values()) {
            String requiredToken = jobs.contains(kind) ? TOKEN : null;
            String failure = kind == DebugEvent.Kind.EXCEPTION ? "java.lang.Error" : null;
            assertDoesNotThrow(() -> new DebugEvent(DebugEvent.Side.SERVER, DebugEvent.Module.CORE,
                    kind, requiredToken, null, DebugEvent.Outcome.NONE, 0, failure, List.of()));
            org.junit.jupiter.api.function.Executable withToken = () -> new DebugEvent(
                    DebugEvent.Side.SERVER, DebugEvent.Module.CORE, kind, TOKEN, null,
                    DebugEvent.Outcome.NONE, 0, failure, List.of());
            if (correlated.contains(kind)) assertDoesNotThrow(withToken);
            else assertThrows(IllegalArgumentException.class, withToken);
            org.junit.jupiter.api.function.Executable withResource = () -> new DebugEvent(
                    DebugEvent.Side.SERVER, DebugEvent.Module.CORE, kind, requiredToken,
                    "minecraft:stone", DebugEvent.Outcome.NONE, 0, failure, List.of());
            if (noResource.contains(kind)) assertThrows(IllegalArgumentException.class, withResource);
            else assertDoesNotThrow(withResource);
            org.junit.jupiter.api.function.Executable withCount = () -> new DebugEvent(
                    DebugEvent.Side.SERVER, DebugEvent.Module.CORE, kind, requiredToken, null,
                    DebugEvent.Outcome.NONE, 1_000_000, failure, List.of());
            if (counted.contains(kind)) assertDoesNotThrow(withCount);
            else assertThrows(IllegalArgumentException.class, withCount);
        }
    }

    @Test void typedFieldsAndResourceBoundary() {
        assertEquals(List.of(), new DebugEvent(DebugEvent.Side.CLIENT, DebugEvent.Module.DEBUG,
                DebugEvent.Kind.STARTUP, null, null, DebugEvent.Outcome.STARTED,
                0, null, null).frames());
        var event = DebugEvent.of(DebugEvent.Side.SERVER, DebugEvent.Module.CORE,
                DebugEvent.Kind.JOB_STARTED, TOKEN, "minecraft:smooth_stone",
                DebugEvent.Outcome.STARTED);
        assertEquals(TOKEN, event.correlation());
        assertEquals(List.of(), event.frames());
        assertEquals("minecraft:smooth_stone", DebugEvent.safeResource("minecraft:smooth_stone"));
        for (var invalid : List.of("c:/absolute/path", "minecraft:../private", "minecraft:/private",
                "minecraft:a/../private", "minecraft:a//private", "minecraft:a/./private",
                "minecraft:a/", "m:a", "minecraft:UPPER", "minecraft:")) {
            assertNull(DebugEvent.safeResource(invalid));
            assertThrows(IllegalArgumentException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                    DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, invalid,
                    DebugEvent.Outcome.STARTED));
        }
        assertNull(DebugEvent.safeResource(null));
        assertNull(DebugEvent.safeResource("minecraft:" + "a".repeat(97)));
        assertThrows(NullPointerException.class, () -> DebugEvent.of(null, DebugEvent.Module.CORE,
                DebugEvent.Kind.STARTUP, null, null, DebugEvent.Outcome.STARTED));
        assertThrows(NullPointerException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER, null,
                DebugEvent.Kind.STARTUP, null, null, DebugEvent.Outcome.STARTED));
        assertThrows(NullPointerException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, null, null, null, DebugEvent.Outcome.STARTED));
        assertThrows(NullPointerException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null, null));
    }

    @Test void eventSpecificFieldsAreBounded() {
        assertThrows(IllegalArgumentException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.JOB_STARTED, null, null,
                DebugEvent.Outcome.STARTED));
        assertThrows(IllegalArgumentException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, "bad", null,
                DebugEvent.Outcome.STARTED));
        assertThrows(IllegalArgumentException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, TOKEN, null,
                DebugEvent.Outcome.STARTED));
        assertThrows(IllegalArgumentException.class, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.DROPPED, null, "minecraft:stone",
                DebugEvent.Outcome.FAILED));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null,
                DebugEvent.Outcome.STARTED, -1, null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null,
                DebugEvent.Outcome.STARTED, 1_000_001, null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null,
                DebugEvent.Outcome.STARTED, 1, null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null,
                DebugEvent.Outcome.STARTED, 0, "path", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.STARTUP, null, null,
                DebugEvent.Outcome.STARTED, 0, null, List.of("java.lang.Error")));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, "minecraft:stone",
                DebugEvent.Outcome.FAILED, 0, "java.lang.Error", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                DebugEvent.Outcome.FAILED, 0, null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                DebugEvent.Outcome.FAILED, 0, "bad/type", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                DebugEvent.Outcome.FAILED, 0, "java.lang.Error", List.of("bad/path")));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                DebugEvent.Outcome.FAILED, 0, "java.lang.Error", List.of("x".repeat(129))));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                DebugEvent.Outcome.FAILED, 0, "java.lang.Error", List.of("a", "b", "c", "d", "e")));
        assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                DebugEvent.Outcome.FAILED, 0, "a".repeat(97), List.of()));
        assertEquals(2, new DebugEvent(DebugEvent.Side.SERVER, DebugEvent.Module.MONITOR,
                DebugEvent.Kind.MONITOR_PAGE, null, null, DebugEvent.Outcome.ACCEPTED,
                2, null, List.of()).count());
        assertEquals(TOKEN, DebugEvent.of(DebugEvent.Side.SERVER, DebugEvent.Module.MONITOR,
                DebugEvent.Kind.MONITOR_HIGHLIGHT, TOKEN, "ae2issuesmonitor:highlight",
                DebugEvent.Outcome.ACCEPTED).correlation());
    }

    @Test void exceptionsDoNotExposeMessagesOrForeignFrames() {
        var error = new IllegalStateException("C:/Users/private/token=secret");
        error.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("com.ctux.Safe", "method", "C:/private/file", 7),
                new StackTraceElement("com.private.UserName", "secret", "private", 8),
                new StackTraceElement("java.bad/name", "method", "path", 1) });
        var event = DebugEvent.failure(DebugEvent.Side.SERVER, DebugEvent.Module.CORE, error);
        assertEquals("java.lang.IllegalStateException", event.failureType());
        assertEquals(List.of("com.ctux.Safe.method", "third_party", "invalid_frame"), event.frames());
        assertFalse(event.toString().contains("secret"));
        assertThrows(NullPointerException.class, () -> DebugEvent.failure(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, null));
        for (var prefix : List.of("appeng.", "net.minecraft.", "net.minecraftforge.",
                "net.neoforged.", "net.fabricmc.", "org.spongepowered.")) {
            var alternate = new IllegalStateException("private");
            alternate.setStackTrace(new StackTraceElement[] {
                    new StackTraceElement(prefix + "Safe", "method", "private", 1) });
            assertEquals(prefix + "Safe.method", DebugEvent.failure(DebugEvent.Side.SERVER,
                    DebugEvent.Module.CORE, alternate).frames().get(0));
        }
        var longFrame = new IllegalStateException("private");
        longFrame.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("com.ctux." + "a".repeat(140), "method", "private", 1) });
        assertEquals(128, DebugEvent.failure(DebugEvent.Side.SERVER, DebugEvent.Module.CORE,
                longFrame).frames().get(0).length());
        for (var raw : List.of("secretUserName", "C:/Users/private", "com.private.Secret.method",
                "java.lang.Error;token=private")) {
            assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                    DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                    DebugEvent.Outcome.FAILED, 0, raw, List.of()));
            assertThrows(IllegalArgumentException.class, () -> new DebugEvent(DebugEvent.Side.SERVER,
                    DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                    DebugEvent.Outcome.FAILED, 0, "java.lang.Error", List.of(raw)));
        }
        assertEquals(List.of("third_party"), new DebugEvent(DebugEvent.Side.SERVER,
                DebugEvent.Module.CORE, DebugEvent.Kind.EXCEPTION, null, null,
                DebugEvent.Outcome.FAILED, 0, "java.lang.Error", List.of("third_party")).frames());
    }
}
