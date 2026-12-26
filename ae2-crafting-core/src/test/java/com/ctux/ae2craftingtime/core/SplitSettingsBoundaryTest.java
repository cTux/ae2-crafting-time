package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitSettingsBoundaryTest {
    @TempDir Path directory;

    private final SplitSettingsRegistry registry = new SplitSettingsRegistry();

    @Test void valuesRoundTripEveryOwnedFieldAndKeepTimeSeparate() {
        var server = new ServerConfig();
        assertNotNull(CoreSettingsValues.server(Map.of()));
        var defaultServer = CoreSettingsValues.server(server);
        assertFalse(defaultServer.containsKey(SplitSettingsRegistry.TIME + ":notifyOnDelayed"));
        var both = CoreSettingsValues.server(server, Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME));
        assertTrue(both.containsKey(SplitSettingsRegistry.TIME + ":notifyOnDelayed"));
        assertEquals(defaultServer, CoreSettingsValues.server(CoreSettingsValues.server(defaultServer)));
        assertEquals(both, CoreSettingsValues.server(CoreSettingsValues.server(both),
                Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME)));
        var editedServer = new LinkedHashMap<>(both);
        editedServer.put(SplitSettingsRegistry.CORE + ":maxSamples", "47");
        editedServer.put(SplitSettingsRegistry.CORE + ":outlierMultiplier", "8.5");
        editedServer.put(SplitSettingsRegistry.CORE + ":minimumNoProgressSeconds", "31");
        editedServer.put(SplitSettingsRegistry.CORE + ":typicalDurationMultiplier", "3.5");
        editedServer.put(SplitSettingsRegistry.CORE + ":enabled", "false");
        assertEquals("47", CoreSettingsValues.server(CoreSettingsValues.server(editedServer)).get(
                SplitSettingsRegistry.CORE + ":maxSamples"));
        assertFalse(CoreSettingsValues.server(CoreSettingsValues.server(editedServer)).containsKey(
                SplitSettingsRegistry.TIME + ":notifyOnDelayed"));
        var client = new ClientConfig();
        assertNotNull(CoreSettingsValues.client(Map.of()));
        var initialClient = CoreSettingsValues.client(client);
        assertEquals(initialClient, CoreSettingsValues.client(CoreSettingsValues.client(initialClient)));
        var editedClient = new LinkedHashMap<>(initialClient);
        editedClient.put(SplitSettingsRegistry.CORE + ":badgeOpacity", "201");
        editedClient.put(SplitSettingsRegistry.CORE + ":badgeColor", "#ABCDEF");
        editedClient.put(SplitSettingsRegistry.CORE + ":textShadow", "false");
        assertEquals(editedClient, CoreSettingsValues.client(CoreSettingsValues.client(editedClient)));
    }

    @Test void contributionIdentityAndCapacityRejectMalformedOwners() {
        assertEquals(OptionFeature.values().length,
                Arrays.stream(OptionFeature.values()).map(feature ->
                        SplitSettingsRegistry.ownerOf(feature) + ":" + feature.key()).distinct().count());
        assertEquals(OptionFeature.values().length,
                Arrays.stream(OptionFeature.values()).map(OptionFeature::key).distinct().count());
        var scope = SplitSettingsRegistry.Scope.CLIENT;
        var kind = SplitSettingsRegistry.Kind.BOOLEAN;
        var valid = new SplitSettingsRegistry.Entry("fixture:flag", "fixture:group", scope,
                kind, "true", 100, 0, 0);
        for (var bad : new SplitSettingsRegistry.Entry[] {
                new SplitSettingsRegistry.Entry(null, valid.category(), scope, kind, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry(valid.id(), null, scope, kind, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry(valid.id(), valid.category(), null, kind, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry(valid.id(), valid.category(), scope, null, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry("fixture:9bad", valid.category(), scope, kind, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry(valid.id(), "fixture:Bad", scope, kind, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry(valid.id(), "fixture:" + "g".repeat(65), scope, kind, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry("fixture:" + "a".repeat(65), valid.category(), scope, kind, "true", 100, 0, 0),
                new SplitSettingsRegistry.Entry("fixture:nan", valid.category(), scope, kind, "true", 100, Double.NaN, 0),
                new SplitSettingsRegistry.Entry("fixture:infinity", valid.category(), scope, kind, "true", 100, 0, Double.POSITIVE_INFINITY),
                new SplitSettingsRegistry.Entry("fixture:reverse", valid.category(), scope, kind, "true", 100, 1, 0)
        }) assertThrows(IllegalArgumentException.class, () -> registry.register(bad), bad.toString());
        registry.register(valid);
        var serverRegistry = new SplitSettingsRegistry();
        int existing = serverRegistry.visible(Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME),
                SplitSettingsRegistry.Scope.SERVER).size();
        for (int i = existing; i < 64; i++) serverRegistry.register(new SplitSettingsRegistry.Entry(
                "fixture:value" + i, "fixture:bulk", SplitSettingsRegistry.Scope.SERVER,
                SplitSettingsRegistry.Kind.BOOLEAN, "true", i + 100, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> serverRegistry.register(new SplitSettingsRegistry.Entry(
                "fixture:overflow", "fixture:bulk", SplitSettingsRegistry.Scope.SERVER,
                SplitSettingsRegistry.Kind.BOOLEAN, "true", 999, 0, 0)));
    }

    @Test void registryValidatesEveryValueKindAndContributionBoundary() {
        var bool = registry.require(SplitSettingsRegistry.CORE + ":enabled", SplitSettingsRegistry.Scope.SERVER);
        assertEquals("true", bool.validate("true"));
        assertThrows(IllegalArgumentException.class, () -> bool.validate("TRUE"));
        assertThrows(IllegalArgumentException.class, () -> bool.validate(null));
        assertThrows(IllegalArgumentException.class, () -> bool.validate("x".repeat(33)));
        var integer = registry.require(SplitSettingsRegistry.CORE + ":maxSamples", SplitSettingsRegistry.Scope.SERVER);
        assertEquals("1", integer.validate("01"));
        assertThrows(IllegalArgumentException.class, () -> integer.validate("0"));
        assertThrows(IllegalArgumentException.class, () -> integer.validate("101"));
        assertThrows(NumberFormatException.class, () -> integer.validate("bad"));
        var decimal = registry.require(SplitSettingsRegistry.CORE + ":outlierMultiplier", SplitSettingsRegistry.Scope.SERVER);
        assertEquals("2.5", decimal.validate("2.5"));
        for (var invalid : new String[] {"NaN", "Infinity", "0.5", "1001"})
            assertThrows(IllegalArgumentException.class, () -> decimal.validate(invalid));
        assertThrows(NumberFormatException.class, () -> decimal.validate("bad"));
        var color = registry.require(SplitSettingsRegistry.CORE + ":badgeColor", SplitSettingsRegistry.Scope.CLIENT);
        assertEquals("#AABBCC", color.validate("#aabbcc"));
        assertThrows(IllegalArgumentException.class, () -> color.validate("#abc"));
        assertThrows(IllegalArgumentException.class, () -> registry.require(color.id(), SplitSettingsRegistry.Scope.SERVER));
        assertThrows(IllegalArgumentException.class, () -> registry.require("absent:key", SplitSettingsRegistry.Scope.CLIENT));

        var entry = new SplitSettingsRegistry.Entry("fixture:value", "fixture:extra",
                SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.INTEGER, "2", 100, 0, 5);
        registry.register(entry);
        assertEquals(entry, registry.require(entry.id(), SplitSettingsRegistry.Scope.CLIENT));
        registry.register(new SplitSettingsRegistry.Entry("second:value", "fixture:extra",
                SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.INTEGER, "3", 101, 0, 5));
        assertEquals(2, registry.visible(Set.of("fixture", "second"), SplitSettingsRegistry.Scope.CLIENT)
                .stream().filter(e -> e.category().equals("fixture:extra")).count());
        assertEquals(1, registry.categories(Set.of("fixture", "second"), SplitSettingsRegistry.Scope.CLIENT)
                .stream().filter("fixture:extra"::equals).count());
        assertThrows(IllegalArgumentException.class, () -> registry.register(entry));
        assertThrows(IllegalArgumentException.class, () -> registry.register(null));
        assertThrows(IllegalArgumentException.class, () -> registry.register(new SplitSettingsRegistry.Entry(
                "bad", "fixture:extra", SplitSettingsRegistry.Scope.CLIENT,
                SplitSettingsRegistry.Kind.BOOLEAN, "true", 1, 0, 0)));
        assertThrows(IllegalArgumentException.class, () -> registry.register(new SplitSettingsRegistry.Entry(
                "fixture:bad", "other:group", SplitSettingsRegistry.Scope.CLIENT,
                SplitSettingsRegistry.Kind.BOOLEAN, "true", 1, 0, 0)));
        assertThrows(IllegalArgumentException.class, () -> registry.register(new SplitSettingsRegistry.Entry(
                "fixture:range", "fixture:extra", SplitSettingsRegistry.Scope.CLIENT,
                SplitSettingsRegistry.Kind.INTEGER, "1", 1, 3, 2)));
        assertThrows(IllegalArgumentException.class, () -> registry.register(new SplitSettingsRegistry.Entry(
                "fixture:invalid", "fixture:extra", SplitSettingsRegistry.Scope.CLIENT,
                SplitSettingsRegistry.Kind.BOOLEAN, "maybe", 1, 0, 0)));
    }

    @Test void importRejectsDirectoriesAndTamperedRecoveryCopies() throws Exception {
        var destination = directory.resolve("core.toml");
        var legacy = directory.resolve("legacy.toml");
        var common = directory.resolve("common.toml");
        for (var path : new Path[] {destination, legacy, common}) {
            Files.createDirectory(path);
            assertThrows(IOException.class, () -> SplitSettingsStore.load(destination, legacy, common,
                    SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry));
            Files.delete(path);
        }
        Files.writeString(legacy, "badgeOpacity = 131\n");
        var bytes = Files.readAllBytes(legacy);
        var digest = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        var backup = directory.resolve("legacy.toml.m5-original-" + digest + ".bak");
        Files.writeString(backup, "tampered");
        assertThrows(IOException.class, () -> SplitSettingsStore.load(destination, legacy, common,
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry));
        assertFalse(Files.exists(destination));
    }

    @Test void concurrentOwnerImportsPreserveOneSharedLegacyBackup() throws Exception {
        var legacy = directory.resolve("ae2craftingtime-client.toml");
        var original = "badgeOpacity = 140\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(legacy, original);
        var workers = Executors.newFixedThreadPool(8);
        var start = new CountDownLatch(1);
        try {
            var results = new java.util.ArrayList<java.util.concurrent.Future<SplitSettingsStore.Loaded>>();
            for (int index = 0; index < 8; index++) {
                final int ownerIndex = index;
                results.add(workers.submit(() -> {
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("import did not start");
                    return SplitSettingsStore.load(directory.resolve("core-" + ownerIndex + ".toml"), legacy,
                            directory.resolve("missing-common.toml"), SplitSettingsRegistry.CORE,
                            SplitSettingsRegistry.Scope.CLIENT, registry);
                }));
            }
            start.countDown();
            for (var result : results) {
                var loaded = result.get(10, TimeUnit.SECONDS);
                assertTrue(loaded.imported());
                assertEquals("140", loaded.values().get(SplitSettingsRegistry.CORE + ":badgeOpacity"));
            }
        } finally {
            workers.shutdownNow();
        }
        var hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
        assertArrayEquals(original, Files.readAllBytes(directory.resolve(
                "ae2craftingtime-client.toml.m5-original-" + hash + ".bak")));
        try (var listed = Files.list(directory)) {
            assertEquals(1, listed.filter(path -> path.toString().endsWith(".bak")).count());
        }
    }

    @Test void defaultImportAndMissingContributorDoNotInventFiles() throws Exception {
        var destination = directory.resolve("core.toml");
        var legacy = directory.resolve("legacy.toml");
        var common = directory.resolve("common.toml");
        var empty = SplitSettingsStore.load(destination, legacy, common, "missing",
                SplitSettingsRegistry.Scope.CLIENT, registry);
        assertTrue(empty.values().isEmpty());
        assertFalse(Files.exists(destination));
        var defaults = SplitSettingsStore.load(destination, legacy, common,
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry);
        assertFalse(defaults.imported());
        assertTrue(Files.exists(destination));
        assertEquals(defaults.values(), SplitSettingsStore.load(destination, legacy, common,
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry).values());
        assertTrue(Files.readString(destination).startsWith("# ae2craftingcore client settings"));
    }

    @Test void sameLegacyAndCommonFileIsReadOnceAndMalformedBackupBlocksSave() throws Exception {
        var common = directory.resolve("common.toml");
        var destination = directory.resolve("core.toml");
        Files.writeString(common, "badgeColor = \"#aabbcc\"\nbadgeOpacity = 140\n");
        var loaded = SplitSettingsStore.load(destination, common, common,
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry);
        assertEquals("#AABBCC", loaded.values().get(SplitSettingsRegistry.CORE + ":badgeColor"));
        try (var listed = Files.list(directory)) {
            assertEquals(1, listed.filter(path -> path.toString().endsWith(".bak")).count());
        }
        var original = Files.readAllBytes(destination);
        var hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
        Files.writeString(directory.resolve("core.toml.m5-original-" + hash + ".bak"), "tampered");
        assertThrows(IOException.class, () -> SplitSettingsStore.save(destination, loaded.values(),
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry));
        assertArrayEquals(original, Files.readAllBytes(destination));
    }

    @Test void quotedColorParsingRejectsPartialAndUnquotedInvalidInputs() throws Exception {
        var destination = directory.resolve("colors.toml");
        Files.writeString(destination, "badgeColor = x\n");
        assertTrue(SplitSettingsStore.load(destination, directory.resolve("legacy"), directory.resolve("common"),
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry)
                .invalidKeys().contains(SplitSettingsRegistry.CORE + ":badgeColor"));
        for (var value : new String[] {"\"#123456", "#123456\"", "\"\""}) {
            Files.writeString(destination, "badgeColor = " + value + "\n");
            assertTrue(SplitSettingsStore.load(destination, directory.resolve("legacy"), directory.resolve("common"),
                    SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry)
                    .invalidKeys().contains(SplitSettingsRegistry.CORE + ":badgeColor"));
        }
    }

    @Test void failedSecondOwnerRemovesNewlyCreatedFirstOwner() throws Exception {
        var first = directory.resolve("new-core.toml");
        var parentFile = directory.resolve("parent-file");
        Files.writeString(parentFile, "blocked");
        var destinations = new LinkedHashMap<String, Path>();
        destinations.put(SplitSettingsRegistry.CORE, first);
        destinations.put(SplitSettingsRegistry.TIME, parentFile.resolve("time.toml"));
        assertThrows(IOException.class, () -> SplitSettingsStore.saveAll(destinations,
                CoreSettingsValues.client(new ClientConfig()), SplitSettingsRegistry.Scope.CLIENT, registry));
        assertFalse(Files.exists(first));
        assertEquals("blocked", Files.readString(parentFile));
    }

    @Test void failedRollbackReportsBothWriteErrorsAndDigestFailureIsExplicit() throws Exception {
        var first = directory.resolve("core.toml");
        var second = directory.resolve("time.toml");
        Files.writeString(first, "badgeOpacity = 139\n");
        var destinations = new LinkedHashMap<String, Path>();
        destinations.put(SplitSettingsRegistry.CORE, first);
        destinations.put(SplitSettingsRegistry.TIME, second);
        var firstWrites = new int[1];
        var failure = assertThrows(IOException.class, () -> SplitSettingsStore.saveAll(destinations,
                CoreSettingsValues.client(new ClientConfig()), SplitSettingsRegistry.Scope.CLIENT,
                registry, (path, bytes) -> {
                    if (path.equals(second)) throw new IOException("second owner failed");
                    if (++firstWrites[0] == 2) throw new IOException("rollback failed");
                    Files.write(path, bytes);
                }));
        assertEquals("second owner failed", failure.getMessage());
        assertEquals(1, failure.getSuppressed().length);
        assertEquals("rollback failed", failure.getSuppressed()[0].getMessage());
        assertThrows(IllegalStateException.class, () -> SplitSettingsStore.sha256(new byte[0], "unknown-digest"));
    }

    private static byte[] packet(int magic, int schema, int action, int revision, boolean editable,
            int requestId, String... pairs) throws IOException {
        var raw = new ByteArrayOutputStream();
        var out = new DataOutputStream(raw);
        out.writeInt(magic); out.writeByte(schema); out.writeByte(action); out.writeInt(revision);
        out.writeBoolean(editable); out.writeInt(requestId); out.writeByte(pairs.length / 2);
        for (int i = 0; i < pairs.length; i += 2) { out.writeUTF(pairs[i]); out.writeUTF(pairs[i + 1]); }
        return raw.toByteArray();
    }

    @Test void wireRejectsMalformedEnvelopesAndCorrelatesOnlySafeUpdates() throws Exception {
        var values = CoreSettingsValues.server(new ServerConfig());
        var update = CoreSettingsWire.encode(new CoreSettingsWire.Message(CoreSettingsWire.Action.UPDATE,
                1, false, 7, values));
        assertEquals(7, CoreSettingsWire.requestIdHint(update));
        assertEquals(0, CoreSettingsWire.requestIdHint(null));
        assertEquals(0, CoreSettingsWire.requestIdHint(new byte[14]));
        assertEquals(0, CoreSettingsWire.requestIdHint(new byte[8193]));
        assertEquals(0, CoreSettingsWire.requestIdHint(packet(0, 1, 2, 1, false, 7)));
        assertEquals(0, CoreSettingsWire.requestIdHint(packet(0x41453243, 2, 2, 1, false, 7)));
        assertEquals(0, CoreSettingsWire.requestIdHint(packet(0x41453243, 1, 0, 1, false, 7)));
        assertEquals(0, CoreSettingsWire.requestIdHint(packet(0x41453243, 1, 2, 1, true, 7)));
        assertEquals(0, CoreSettingsWire.requestIdHint(packet(0x41453243, 1, 2, 1, false, -1)));
        for (var bytes : new byte[][] {null, new byte[0], packet(0, 1, 2, 1, false, 7),
                packet(0x41453243, 2, 2, 1, false, 7),
                packet(0x41453243, 1, 99, 1, false, 7),
                packet(0x41453243, 1, 0, 1, false, 7),
                packet(0x41453243, 1, 2, -1, false, 7),
                packet(0x41453243, 1, 2, 1, false, -1),
                packet(0x41453243, 1, 2, 1, true, 7)})
            assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(bytes,
                    CoreSettingsWire.Action.UPDATE, registry));
        var request = CoreSettingsWire.encode(new CoreSettingsWire.Message(CoreSettingsWire.Action.REQUEST,
                0, false, 0, Map.of()));
        assertEquals(Map.of(), CoreSettingsWire.decode(request, CoreSettingsWire.Action.REQUEST, registry).values());
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(
                packet(0x41453243, 1, 0, 0, false, 1), CoreSettingsWire.Action.REQUEST, registry));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(
                packet(0x41453243, 1, 0, 0, false, 0, "ae2craftingcore:enabled", "true"),
                CoreSettingsWire.Action.REQUEST, registry));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(Arrays.copyOf(update, 16),
                CoreSettingsWire.Action.UPDATE, registry));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(
                Arrays.copyOf(update, update.length + 1), CoreSettingsWire.Action.UPDATE, registry));
    }

    @Test void wireRejectsMalformedPayloadsAndIncompleteOwnerSnapshots() throws Exception {
        assertThrows(IllegalStateException.class, () -> CoreSettingsWire.encode(
                new CoreSettingsWire.Message(CoreSettingsWire.Action.REQUEST, 0, false, 0, Map.of()),
                ignored -> new OutputStream() {
                    @Override public void write(int value) throws IOException { throw new IOException("closed output"); }
                }));
        assertEquals(0, CoreSettingsWire.requestIdHint(CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.SNAPSHOT, 0, false, 0, Map.of()))));
        var values = CoreSettingsValues.server(new ServerConfig());
        var tooMany = new LinkedHashMap<String, String>();
        for (int i = 0; i < 65; i++) tooMany.put("fixture:value" + i, "true");
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.UPDATE, 0, false, 1, tooMany)));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.UPDATE, 0, false, 1, Map.of("a".repeat(65), "true"))));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.UPDATE, 0, false, 1, Map.of("ae2craftingcore:enabled", "x".repeat(33)))));
        var wideUtf = new LinkedHashMap<String, String>();
        for (int i = 0; i < 64; i++) wideUtf.put("鍵".repeat(60) + String.format("%04d", i), "値".repeat(32));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.UPDATE, 0, false, 1, wideUtf)));

        var count = packet(0x41453243, 1, 2, 1, false, 1);
        count[15] = 65;
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(count,
                CoreSettingsWire.Action.UPDATE, registry));
        for (var pair : new String[][] {
                {"a".repeat(65), "true"}, {"ae2craftingcore:enabled", "x".repeat(33)},
                {"ae2craftingtime:notifyOnDelayed", "true"},
                {"ae2craftingcore:badgeOpacity", "25"},
                {"ae2craftingcore:enabled", "maybe"}
        }) assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(
                packet(0x41453243, 1, 2, 1, false, 1, pair[0], pair[1]),
                CoreSettingsWire.Action.UPDATE, registry));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(
                packet(0x41453243, 1, 2, 1, false, 1, "ae2craftingcore:enabled", "true"),
                CoreSettingsWire.Action.UPDATE, registry));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(
                packet(0x41453243, 1, 1, 1, true, 1, "ae2craftingtime:notifyOnDelayed", "true"),
                CoreSettingsWire.Action.SNAPSHOT, registry,
                Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME)));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(
                packet(0x41453243, 1, 1, 1, true, 1, "ae2craftingcore:enabled", "true"),
                CoreSettingsWire.Action.SNAPSHOT, registry));
        var full = CoreSettingsWire.encode(new CoreSettingsWire.Message(CoreSettingsWire.Action.SNAPSHOT,
                2, true, 4, values));
        assertEquals(values, CoreSettingsWire.decode(full, CoreSettingsWire.Action.SNAPSHOT,
                registry).values());
        assertTrue(CoreSettingsWire.decode(full, CoreSettingsWire.Action.SNAPSHOT, registry).editable());
    }

    @Test void clientKeepsAbsentOptionalServerOwnerOpaqueForAuthorizedRoundTrip() {
        var serverRegistry = new SplitSettingsRegistry();
        var debug = new SplitSettingsRegistry.Entry("ae2craftingdebug:maxFileKiB",
                "ae2craftingdebug:storage", SplitSettingsRegistry.Scope.SERVER,
                SplitSettingsRegistry.Kind.INTEGER, "512", 1000, 64, 8192);
        serverRegistry.register(debug);
        var core = CoreSettingsValues.server(new ServerConfig());
        var all = new LinkedHashMap<>(core);
        all.put(debug.id(), "1024");
        var snapshot = CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.SNAPSHOT, 7, true, 3, all));
        var received = CoreSettingsWire.decodeClientSnapshot(snapshot, registry,
                Set.of(SplitSettingsRegistry.CORE));
        assertEquals(all, received.values());
        assertEquals(7, received.revision());
        assertTrue(received.editable());
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(snapshot,
                CoreSettingsWire.Action.SNAPSHOT, registry));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decodeClientSnapshot(
                snapshot, registry, Set.of(SplitSettingsRegistry.CORE, "ae2craftingdebug")));

        var edited = new LinkedHashMap<>(received.values());
        edited.put(SplitSettingsRegistry.CORE + ":maxSamples", "23");
        var update = CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.UPDATE, received.revision(), false, 4, edited));
        assertEquals(edited, CoreSettingsWire.decode(update, CoreSettingsWire.Action.UPDATE,
                serverRegistry, Set.of(SplitSettingsRegistry.CORE, "ae2craftingdebug")).values());
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(update,
                CoreSettingsWire.Action.UPDATE, registry));

        var incomplete = new LinkedHashMap<>(all);
        incomplete.remove(SplitSettingsRegistry.CORE + ":maxSamples");
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decodeClientSnapshot(
                CoreSettingsWire.encode(new CoreSettingsWire.Message(CoreSettingsWire.Action.SNAPSHOT,
                        7, true, 3, incomplete)), registry, Set.of(SplitSettingsRegistry.CORE)));
        for (var invalid : new String[] {"ae2craftingcore:unknown", "bad owner:key",
                "ae2craftingdebug:bad-key", "ae2craftingdebugmissingcolon"}) {
            var bad = new LinkedHashMap<>(core);
            bad.put(invalid, "1");
            assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decodeClientSnapshot(
                    CoreSettingsWire.encode(new CoreSettingsWire.Message(CoreSettingsWire.Action.SNAPSHOT,
                            7, true, 3, bad)), registry, Set.of(SplitSettingsRegistry.CORE)));
        }
        var badValue = new LinkedHashMap<>(all);
        badValue.put(debug.id(), "1\n2");
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decodeClientSnapshot(
                CoreSettingsWire.encode(new CoreSettingsWire.Message(CoreSettingsWire.Action.SNAPSHOT,
                        7, true, 3, badValue)), registry, Set.of(SplitSettingsRegistry.CORE)));
        registry.register(new SplitSettingsRegistry.Entry("clientonly:enabled", "clientonly:appearance",
                SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.BOOLEAN,
                "true", 1001, 0, 0));
        var clientOnly = new LinkedHashMap<>(core);
        clientOnly.put("clientonly:enabled", "true");
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decodeClientSnapshot(
                CoreSettingsWire.encode(new CoreSettingsWire.Message(CoreSettingsWire.Action.SNAPSHOT,
                        7, true, 3, clientOnly)), registry, Set.of(SplitSettingsRegistry.CORE)));
    }
}
