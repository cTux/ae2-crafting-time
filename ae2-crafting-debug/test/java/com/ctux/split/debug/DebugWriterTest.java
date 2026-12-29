package com.ctux.split.debug;

import static org.junit.jupiter.api.Assertions.*;

import com.ctux.ae2craftingtime.core.DebugEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DebugWriterTest {
    private static final String PROCESS = "0123456789abcdef0123456789abcdef";
    @TempDir Path temporary;

    private static DebugEvent event() {
        return DebugEvent.of(DebugEvent.Side.SERVER, DebugEvent.Module.CORE,
                DebugEvent.Kind.STARTUP, null, "ae2craftingcore:startup", DebugEvent.Outcome.STARTED);
    }

    @Test void rejectsEventsFromAnotherSideAndAfterShutdown() throws Exception {
        var directory = temporary.resolve("admission");
        var writer = new DebugWriter(directory, DebugLimits.DEFAULT,
                DebugEvent.Side.SERVER, PROCESS, ignored -> { });
        try (writer) {
            assertFalse(writer.submit(null));
            assertFalse(writer.submit(DebugEvent.of(DebugEvent.Side.CLIENT, DebugEvent.Module.DEBUG,
                    DebugEvent.Kind.STARTUP, null, null, DebugEvent.Outcome.STARTED)));
            assertTrue(writer.submit(event()));
        }
        assertFalse(writer.submit(event()));
        writer.close();
        try (var files = Files.list(directory)) {
            var logs = files.filter(file -> file.toString().endsWith(".jsonl")).toList();
            assertEquals(1, logs.size());
            assertEquals(1, Files.readAllLines(logs.get(0)).size());
        }
    }

    @Test void pruningRequiresAReadableBoundedOwnershipMarker() throws Exception {
        var directory = Files.createDirectory(temporary.resolve("ownership"));
        var warnings = new ArrayList<String>();
        var foreign = new ArrayList<Path>();
        for (int i = 0; i < 3; i++) {
            var log = directory.resolve("debug-" + PROCESS + "-server-" + PROCESS + "-000" + i + ".jsonl");
            Files.writeString(log, "foreign");
            Files.setLastModifiedTime(log, java.nio.file.attribute.FileTime.from(Instant.EPOCH));
            var marker = log.resolveSibling(log.getFileName() + ".lock");
            if (i == 1) Files.writeString(marker, "x".repeat(161));
            if (i == 2) Files.write(marker, new byte[] {(byte) 0xff});
            foreign.add(log);
        }
        for (int session = 0; session < 2; session++) {
            try (var writer = new DebugWriter(directory, new DebugLimits(4, 1),
                    DebugEvent.Side.SERVER, PROCESS, warnings::add)) {
                assertTrue(writer.submit(event()));
            }
        }
        for (var log : foreign) assertEquals("foreign", Files.readString(log));
        try (var files = Files.list(directory)) {
            assertEquals(4, files.filter(file -> file.toString().endsWith(".jsonl")).count());
        }
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test @org.junit.jupiter.api.condition.EnabledOnOs(org.junit.jupiter.api.condition.OS.LINUX)
    void linkedAncestorCannotRedirectDebugOutput() throws Exception {
        var target = Files.createDirectory(temporary.resolve("foreign"));
        var link = Files.createSymbolicLink(temporary.resolve("link"), target);
        var warnings = new ArrayList<String>();
        try (var writer = new DebugWriter(link.resolve("logs"), DebugLimits.DEFAULT,
                DebugEvent.Side.SERVER, PROCESS, warnings::add)) {
            for (int i = 0; i < 200 && !writer.failed(); i++) Thread.sleep(10);
            assertTrue(writer.failed());
            assertFalse(writer.submit(event()));
        }
        assertTrue(Files.notExists(target.resolve("logs")));
        assertTrue(warnings.stream().anyMatch(message -> message.contains("disabled")));
    }

    @Test void unusedSessionDoesNotLeaveAnEmptyFile() throws Exception {
        var directory = temporary.resolve("logs/ae2-crafting");
        try (var writer = new DebugWriter(directory, new DebugLimits(4, 2),
                DebugEvent.Side.CLIENT, PROCESS, ignored -> { })) {
            awaitReady(writer);
        }
        try (var files = Files.list(directory)) {
            assertTrue(files.noneMatch(path -> path.getFileName().toString().endsWith(".jsonl")));
        }
    }

    @Test void codecHasFixedSchemaAndRejectsSessionForgery() {
        assertThrows(IllegalArgumentException.class, () -> DebugLogCodec.encode(event(), null, PROCESS, 1, Instant.EPOCH));
        var line = DebugLogCodec.encode(event(), PROCESS, PROCESS, 1, Instant.EPOCH);
        assertTrue(line.startsWith("{\"schema\":1,\"timestamp\":\"1970-01-01T00:00:00Z\""));
        assertTrue(line.contains("\"resource\":\"ae2craftingcore:startup\""));
        assertFalse(line.contains("player"));
        assertThrows(IllegalArgumentException.class, () -> DebugLogCodec.encode(event(), "bad", PROCESS, 1, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> DebugLogCodec.encode(event(), PROCESS, "bad", 1, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> DebugLogCodec.encode(event(), PROCESS, PROCESS, 0, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> DebugLogCodec.encode(event(), PROCESS, PROCESS, 1, null));
        assertEquals(8192L * 1024L, DebugLimits.DEFAULT.maxFileBytes());
        var boundedFailure = new DebugEvent(DebugEvent.Side.SERVER, DebugEvent.Module.CORE,
                DebugEvent.Kind.EXCEPTION, null, null, DebugEvent.Outcome.FAILED, 0,
                "java.lang.IllegalStateException", List.of(
                        "com.ctux." + "a".repeat(110), "appeng." + "b".repeat(110),
                        "net.minecraft." + "c".repeat(100), "third_party"));
        assertTrue(DebugLogCodec.encode(boundedFailure, PROCESS, PROCESS, 2, Instant.EPOCH)
                .getBytes(StandardCharsets.UTF_8).length <= DebugLogCodec.MAX_RECORD_BYTES);
        assertThrows(IllegalArgumentException.class, () -> new DebugLimits(3, 1));
        assertThrows(IllegalArgumentException.class, () -> new DebugLimits(65537, 1));
        assertThrows(IllegalArgumentException.class, () -> new DebugLimits(4, 0));
        assertThrows(IllegalArgumentException.class, () -> new DebugLimits(4, 21));
    }

    @Test void rotatesWithinBoundAndRetainsOnlyClosedFilesAcrossSessions() throws Exception {
        var directory = temporary.resolve("logs/ae2-crafting");
        var warnings = new ArrayList<String>();
        try (var first = new DebugWriter(directory, new DebugLimits(4, 2),
                DebugEvent.Side.SERVER, PROCESS, warnings::add)) {
            for (int i = 0; i < 120; i++) assertTrue(first.submit(event()));
        }
        List<Path> files;
        try (var stream = Files.list(directory)) {
            files = stream.filter(path -> path.getFileName().toString().endsWith(".jsonl")).toList();
        }
        assertEquals(2, files.size());
        for (var file : files) {
            assertTrue(Files.size(file) <= 4096);
            assertTrue(Files.readString(file).lines().allMatch(line -> line.startsWith("{\"schema\":1,")));
        }
        assertTrue(files.stream().anyMatch(file -> {
            try { return Files.size(file) >= 3500; }
            catch (Exception error) { throw new RuntimeException(error); }
        }));
        var foreign = directory.resolve("debug-foreign.jsonl");
        Files.writeString(foreign, "private foreign evidence", StandardCharsets.UTF_8);
        var plausibleForeign = directory.resolve("debug-aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa-server-" +
                "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb-0000.jsonl");
        Files.writeString(plausibleForeign, "private plausible evidence", StandardCharsets.UTF_8);
        Files.writeString(directory.resolve(plausibleForeign.getFileName() + ".lock"), "foreign marker");
        try (var second = new DebugWriter(directory, new DebugLimits(4, 2),
                DebugEvent.Side.SERVER, "fedcba9876543210fedcba9876543210", warnings::add)) {
            assertTrue(second.submit(event()));
        }
        assertEquals("private foreign evidence", Files.readString(foreign));
        assertEquals("private plausible evidence", Files.readString(plausibleForeign));
        try (var stream = Files.list(directory)) {
            assertEquals(3, stream.filter(path -> path.getFileName().toString().matches(
                    "debug-[a-f0-9]{32}-server-[a-f0-9]{32}-[0-9]{4}\\.jsonl")).count());
        }
        assertTrue(warnings.isEmpty());
    }

    @Test void activeSessionAndUnavailableDestinationDoNotDeleteForeignData() throws Exception {
        var directory = temporary.resolve("logs/ae2-crafting");
        var warnings = new ArrayList<String>();
        try (var active = new DebugWriter(directory, new DebugLimits(4, 1),
                DebugEvent.Side.SERVER, PROCESS, warnings::add)) {
            assertTrue(active.submit(event()));
            awaitReady(active);
            try (var other = new DebugWriter(directory, new DebugLimits(4, 1),
                    DebugEvent.Side.CLIENT, "fedcba9876543210fedcba9876543210", warnings::add)) {
                assertTrue(other.submit(DebugEvent.of(DebugEvent.Side.CLIENT, DebugEvent.Module.DEBUG,
                        DebugEvent.Kind.STARTUP, null, null, DebugEvent.Outcome.STARTED)));
                awaitReady(other);
            }
            try (var stream = Files.list(directory)) {
                assertEquals(2, stream.filter(path -> path.getFileName().toString().endsWith(".jsonl")).count());
            }
        }
        Files.createDirectories(temporary.resolve("blocked"));
        var blocked = temporary.resolve("blocked/ae2-crafting");
        Files.writeString(blocked, "sentinel");
        try (var unavailable = new DebugWriter(blocked, DebugLimits.DEFAULT,
                DebugEvent.Side.SERVER, PROCESS, warnings::add)) {
            for (int i = 0; i < 100 && !unavailable.failed(); i++) Thread.sleep(10);
            assertTrue(unavailable.failed());
            assertFalse(unavailable.ready());
        }
        assertEquals("sentinel", Files.readString(blocked));
        assertThrows(IllegalArgumentException.class, () -> new DebugWriter(directory,
                DebugLimits.DEFAULT, DebugEvent.Side.SERVER, "bad", warnings::add));
    }

    @Test void failedPruningRetainsTheClosedEvidence() throws Exception {
        var directory = temporary.resolve("prune/ae2-crafting");
        Files.createDirectories(directory.resolve(".retention.lock"));
        var warnings = new ArrayList<String>();
        try (var writer = new DebugWriter(directory, new DebugLimits(4, 1),
                DebugEvent.Side.SERVER, PROCESS, warnings::add)) {
            assertTrue(writer.submit(event()));
        }
        try (var files = Files.list(directory)) {
            assertEquals(1, files.filter(path -> path.getFileName().toString().endsWith(".jsonl")).count());
        }
        assertTrue(warnings.stream().anyMatch(message -> message.contains("close failed")));
    }

    @Test void overflowIsBoundedAndRestartHasASeparateSession() throws Exception {
        var directory = temporary.resolve("overflow");
        var latch = new CountDownLatch(1);
        var warnings = new ArrayList<String>();
        String firstSession;
        try (var first = new DebugWriter(directory, new DebugLimits(64, 20),
                DebugEvent.Side.SERVER, PROCESS, warnings::add, latch::await,
                (channel, bytes) -> channel.write(bytes), 2000)) {
            firstSession = first.sessionToken();
            for (int i = 0; i < 1024; i++) assertTrue(first.submit(event()));
            assertFalse(first.submit(event()));
            assertEquals(1, first.dropped());
            latch.countDown();
        }
        assertFalse(warnings.stream().anyMatch(message -> message.contains("disabled")));
        try (var second = new DebugWriter(directory, new DebugLimits(64, 20),
                DebugEvent.Side.SERVER, PROCESS, warnings::add)) {
            assertNotEquals(firstSession, second.sessionToken());
            assertTrue(second.submit(event()));
        }
        try (var stream = Files.list(directory)) {
            assertTrue(stream.filter(path -> path.getFileName().toString().endsWith(".jsonl"))
                    .map(path -> {
                        try { return Files.readString(path); }
                        catch (Exception error) { throw new RuntimeException(error); }
                    }).anyMatch(content -> content.contains("\"event\":\"dropped\"")));
        }
    }

    @Test void partialWriteIsTruncatedAndShutdownIsBounded() throws Exception {
        var directory = temporary.resolve("partial");
        var warnings = new ArrayList<String>();
        try (var writer = new DebugWriter(directory, new DebugLimits(4, 2),
                DebugEvent.Side.SERVER, PROCESS, warnings::add, () -> { },
                (channel, bytes) -> {
                    int end = bytes.limit();
                    bytes.limit(bytes.position() + 1);
                    channel.write(bytes);
                    bytes.limit(end);
                    throw new java.io.IOException("private destination detail");
                }, 2000)) {
            assertTrue(writer.submit(event()));
            for (int i = 0; i < 200 && !writer.failed(); i++) Thread.sleep(10);
            assertTrue(writer.failed());
        }
        try (var stream = Files.list(directory)) {
            var evidence = stream.filter(path -> path.getFileName().toString().endsWith(".jsonl")).toList();
            assertEquals(1, evidence.size());
            assertEquals(0, Files.size(evidence.get(0)));
        }
        assertTrue(warnings.stream().noneMatch(message -> message.contains("private destination detail")));

        var gate = new CountDownLatch(1);
        long started = System.nanoTime();
        try (var held = new DebugWriter(temporary.resolve("shutdown"), new DebugLimits(4, 2),
                DebugEvent.Side.SERVER, PROCESS, warnings::add, gate::await,
                (channel, bytes) -> channel.write(bytes), 1)) {
            assertTrue(held.submit(event()));
        }
        assertTrue(warnings.stream().anyMatch(message -> message.contains("shutdown discarded")));
        assertTrue(System.nanoTime() - started < java.util.concurrent.TimeUnit.SECONDS.toNanos(5));
        gate.countDown();
    }

    private static void awaitReady(DebugWriter writer) throws InterruptedException {
        for (int i = 0; i < 200 && !writer.ready() && !writer.failed(); i++) Thread.sleep(10);
        assertTrue(writer.ready());
    }
}
