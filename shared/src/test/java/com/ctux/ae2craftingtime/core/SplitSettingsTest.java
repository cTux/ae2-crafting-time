package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitSettingsTest {
    @TempDir Path directory;

    @Test void everyLegacyKeyHasOneOwnerAndOrderedContributionCategories() {
        var entries = SplitSettingsRegistry.builtInEntries();
        assertEquals(entries.size(), entries.stream().map(SplitSettingsRegistry.Entry::id).distinct().count());
        for (var feature : OptionFeature.values()) {
            var matches = entries.stream().filter(entry -> entry.key().equals(feature.key())
                    && entry.scope() == (feature.owner() == OptionFeature.Owner.CLIENT
                    ? SplitSettingsRegistry.Scope.CLIENT : SplitSettingsRegistry.Scope.SERVER)).toList();
            assertEquals(1, matches.size(), feature.key());
            assertEquals(SplitSettingsRegistry.ownerOf(feature), matches.get(0).owner());
        }
        for (var key : java.util.List.of("badgeOpacity", "maxSamples", "outlierMultiplier",
                "minimumNoProgressSeconds", "typicalDurationMultiplier", "planSort", "statusSort"))
            assertEquals(1, entries.stream().filter(entry -> entry.key().equals(key)).count(), key);
        for (var color : ClientConfig.Color.values()) {
            var matches = entries.stream().filter(entry -> entry.key().equals(ClientConfigFile.colorKey(color))).toList();
            assertEquals(1, matches.size(), color.name());
            assertEquals(color == ClientConfig.Color.BADGE ? SplitSettingsRegistry.CORE : SplitSettingsRegistry.TIME,
                    matches.get(0).owner());
        }
        var registry = new SplitSettingsRegistry();
        var appearance = registry.visible(Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME),
                SplitSettingsRegistry.Scope.CLIENT).stream()
                .filter(entry -> entry.category().equals(SplitSettingsRegistry.CORE + ":appearance")).toList();
        assertTrue(appearance.stream().anyMatch(entry -> entry.owner().equals(SplitSettingsRegistry.CORE)));
        assertTrue(appearance.stream().anyMatch(entry -> entry.owner().equals(SplitSettingsRegistry.TIME)));
        assertEquals(1, registry.categories(Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME),
                SplitSettingsRegistry.Scope.CLIENT).stream().filter((SplitSettingsRegistry.CORE + ":appearance")::equals).count());
        assertFalse(registry.categories(Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME),
                SplitSettingsRegistry.Scope.CLIENT).contains(SplitSettingsRegistry.TIME + ":appearance"));
        assertEquals(0, registry.categories(Set.of("missing"), SplitSettingsRegistry.Scope.CLIENT).size());
        registry.register(new SplitSettingsRegistry.Entry("fixture:one", "fixture:extra",
                SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.BOOLEAN, "false", 900, 0, 0));
        registry.register(new SplitSettingsRegistry.Entry("fixture:two", "fixture:extra",
                SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.INTEGER, "2", 901, 0, 5));
        assertEquals(java.util.List.of("fixture:extra"), registry.categories(Set.of("fixture"),
                SplitSettingsRegistry.Scope.CLIENT));
        assertThrows(IllegalArgumentException.class, () -> registry.register(new SplitSettingsRegistry.Entry(
                "fixture:one", "fixture:extra", SplitSettingsRegistry.Scope.CLIENT,
                SplitSettingsRegistry.Kind.BOOLEAN, "false", 0, 0, 0)));
    }

    @Test void importPreservesOriginalAndSecondLoadKeepsEditsAndUnknowns() throws Exception {
        var legacy = directory.resolve("ae2craftingtime-client.toml");
        var dest = directory.resolve("ae2craftingcore-client.toml");
        var common = directory.resolve("ae2craftingtime-common.toml");
        Files.writeString(legacy, "badgeOpacity = 139\nbadgeBackground = true\nfutureKey = 27\n");
        var original = Files.readAllBytes(legacy);
        var first = SplitSettingsStore.load(dest, legacy, common, SplitSettingsRegistry.CORE,
                SplitSettingsRegistry.Scope.CLIENT, new SplitSettingsRegistry());
        assertTrue(first.imported());
        assertEquals("139", first.values().get("ae2craftingcore:badgeOpacity"));
        assertArrayEquals(original, Files.readAllBytes(legacy));
        assertEquals(1, Files.list(directory).filter(path -> path.getFileName().toString().endsWith(".bak")).count());
        var edited = new LinkedHashMap<>(first.values());
        edited.put("ae2craftingcore:badgeOpacity", "201");
        Files.writeString(dest, Files.readString(dest) + "futureKey = 27\n");
        SplitSettingsStore.save(dest, edited, SplitSettingsRegistry.CORE,
                SplitSettingsRegistry.Scope.CLIENT, new SplitSettingsRegistry());
        var second = SplitSettingsStore.load(dest, legacy, common, SplitSettingsRegistry.CORE,
                SplitSettingsRegistry.Scope.CLIENT, new SplitSettingsRegistry());
        assertFalse(second.imported());
        assertEquals("201", second.values().get("ae2craftingcore:badgeOpacity"));
        assertTrue(Files.readString(dest).contains("futureKey = 27"));
        assertArrayEquals(original, Files.readAllBytes(legacy));
    }

    @Test void samePathTimeImportAndInvalidFieldsRemainRecoverable() throws Exception {
        var path = directory.resolve("ae2craftingtime-server.toml");
        Files.writeString(path, "notifyOnDelayed = false\nmaxSamples = 17\nshowChatMessages = maybe\n");
        var original = Files.readAllBytes(path);
        var first = SplitSettingsStore.load(path, path, directory.resolve("common.toml"),
                SplitSettingsRegistry.TIME, SplitSettingsRegistry.Scope.SERVER, new SplitSettingsRegistry());
        assertEquals("false", first.values().get("ae2craftingtime:notifyOnDelayed"));
        assertTrue(first.invalidKeys().contains("ae2craftingtime:showChatMessages"));
        assertTrue(Files.readString(path).contains("maxSamples = 17"));
        var backup = Files.list(directory).filter(file -> file.toString().endsWith(".bak"))
                .findFirst().orElseThrow();
        assertArrayEquals(original, Files.readAllBytes(backup));
        assertFalse(SplitSettingsStore.load(path, path, directory.resolve("common.toml"),
                SplitSettingsRegistry.TIME, SplitSettingsRegistry.Scope.SERVER,
                new SplitSettingsRegistry()).imported());
    }

    @Test void scopedLegacyOverridesCommonPerFieldAndRetainsBothSources() throws Exception {
        var common = directory.resolve("ae2craftingtime-common.toml");
        var legacy = directory.resolve("ae2craftingtime-client.toml");
        var dest = directory.resolve("ae2craftingcore-client.toml");
        Files.writeString(common, "textShadow = true\nbadgeOpacity = 128\n");
        Files.writeString(legacy, "badgeOpacity = 139\n");
        var loaded = SplitSettingsStore.load(dest, legacy, common, SplitSettingsRegistry.CORE,
                SplitSettingsRegistry.Scope.CLIENT, new SplitSettingsRegistry());
        assertEquals("true", loaded.values().get("ae2craftingcore:textShadow"));
        assertEquals("139", loaded.values().get("ae2craftingcore:badgeOpacity"));
        assertEquals(2, Files.list(directory).filter(path -> path.toString().endsWith(".bak")).count());
    }

    @Test void failedReplacementPreservesTheEstablishedSettingsFile() throws Exception {
        var path = directory.resolve("ae2craftingcore-client.toml");
        Files.writeString(path, "badgeOpacity = 139\nfutureKey = 27\n");
        var original = Files.readAllBytes(path);
        var values = new LinkedHashMap<>(CoreSettingsValues.client(new ClientConfig()));
        values.put("ae2craftingcore:badgeOpacity", "999");
        assertThrows(IllegalArgumentException.class, () -> SplitSettingsStore.save(path, values,
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, new SplitSettingsRegistry()));
        assertArrayEquals(original, Files.readAllBytes(path));
        assertTrue(Files.list(directory).noneMatch(file -> file.getFileName().toString().endsWith(".tmp")));
    }

    @Test void wireRejectsWrongOwnerDuplicateInvalidAndOversizedValues() throws Exception {
        var registry = new SplitSettingsRegistry();
        var values = CoreSettingsValues.server(new ServerConfig());
        var message = new CoreSettingsWire.Message(CoreSettingsWire.Action.UPDATE, 4, false, 9, values);
        assertEquals(message, CoreSettingsWire.decode(CoreSettingsWire.encode(message),
                CoreSettingsWire.Action.UPDATE, registry));
        var coreOnlySnapshot = new CoreSettingsWire.Message(CoreSettingsWire.Action.SNAPSHOT,
                4, true, 0, values);
        assertEquals(coreOnlySnapshot, CoreSettingsWire.decode(CoreSettingsWire.encode(coreOnlySnapshot),
                CoreSettingsWire.Action.SNAPSHOT, registry,
                Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME)));
        var both = CoreSettingsValues.server(new ServerConfig(),
                Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME));
        assertEquals(both, CoreSettingsWire.decode(CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.UPDATE, 4, false, 10, both)),
                CoreSettingsWire.Action.UPDATE, registry,
                Set.of(SplitSettingsRegistry.CORE, SplitSettingsRegistry.TIME)).values());
        var bad = new LinkedHashMap<>(values);
        bad.put("ae2craftingcore:maxSamples", "101");
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(CoreSettingsWire.encode(
                new CoreSettingsWire.Message(CoreSettingsWire.Action.UPDATE, 4, false, 9, bad)),
                CoreSettingsWire.Action.UPDATE, registry));
        bad.remove("ae2craftingcore:maxSamples");
        bad.put("ae2craftingtime:notifyOnDelayed", "true");
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(CoreSettingsWire.encode(
                new CoreSettingsWire.Message(CoreSettingsWire.Action.UPDATE, 4, false, 9, bad)),
                CoreSettingsWire.Action.UPDATE, registry));
        var raw = new ByteArrayOutputStream();
        var out = new DataOutputStream(raw);
        out.writeInt(0x41453243); out.writeByte(1); out.writeByte(2); out.writeInt(4);
        out.writeBoolean(false); out.writeInt(9); out.writeByte(2);
        out.writeUTF("ae2craftingcore:maxSamples"); out.writeUTF("17");
        out.writeUTF("ae2craftingcore:maxSamples"); out.writeUTF("18");
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(raw.toByteArray(),
                CoreSettingsWire.Action.UPDATE, registry));
        assertThrows(IllegalArgumentException.class, () -> CoreSettingsWire.decode(new byte[8193],
                CoreSettingsWire.Action.UPDATE, registry));
    }

    @Test void contributorCanJoinExistingCategoryAndReturnAfterRemoval() throws Exception {
        var registry = new SplitSettingsRegistry();
        registry.register(new SplitSettingsRegistry.Entry("fixture:extra", "ae2craftingcore:appearance",
                SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.INTEGER, "1", 1000, 0, 5));
        assertEquals(java.util.List.of("ae2craftingcore:appearance"), registry.categories(
                Set.of("fixture"), SplitSettingsRegistry.Scope.CLIENT));
        var path = directory.resolve("fixture-client.toml");
        var legacy = directory.resolve("legacy.toml");
        var common = directory.resolve("common.toml");
        Files.writeString(legacy, "extra = 3\n");
        assertEquals("3", SplitSettingsStore.load(path, legacy, common, "fixture",
                SplitSettingsRegistry.Scope.CLIENT, registry).values().get("fixture:extra"));
        SplitSettingsStore.save(path, Map.of("fixture:extra", "4"), "fixture",
                SplitSettingsRegistry.Scope.CLIENT, registry);
        var retained = Files.readAllBytes(path);
        var absent = new SplitSettingsRegistry();
        assertTrue(SplitSettingsStore.load(path, legacy, common, "fixture",
                SplitSettingsRegistry.Scope.CLIENT, absent).values().isEmpty());
        SplitSettingsStore.save(path, Map.of(), "fixture", SplitSettingsRegistry.Scope.CLIENT, absent);
        assertArrayEquals(retained, Files.readAllBytes(path));
        assertEquals("4", SplitSettingsStore.load(path, legacy, common, "fixture",
                SplitSettingsRegistry.Scope.CLIENT, registry).values().get("fixture:extra"));
        var empty = directory.resolve("empty-client.toml");
        SplitSettingsStore.save(empty, Map.of(), "empty", SplitSettingsRegistry.Scope.CLIENT, registry);
        assertFalse(Files.exists(empty));
    }

    @Test void multiOwnerPreflightCannotPersistOnlyTheFirstOwner() throws Exception {
        var registry = new SplitSettingsRegistry();
        var first = directory.resolve("core.toml");
        var blocked = directory.resolve("blocked.toml");
        Files.writeString(first, "badgeOpacity = 139\n");
        Files.createDirectory(blocked);
        var destinations = new LinkedHashMap<String, Path>();
        destinations.put(SplitSettingsRegistry.CORE, first);
        destinations.put(SplitSettingsRegistry.TIME, blocked);
        var original = Files.readAllBytes(first);
        assertThrows(java.io.IOException.class, () -> SplitSettingsStore.saveAll(destinations,
                Map.of("ae2craftingcore:badgeOpacity", "140"), SplitSettingsRegistry.Scope.CLIENT, registry));
        assertArrayEquals(original, Files.readAllBytes(first));
    }

    @Test void laterOwnerIoFailureRollsBackEarlierOwnerBytes() throws Exception {
        var first = directory.resolve("core.toml");
        Files.writeString(first, "badgeOpacity = 139\n");
        var original = Files.readAllBytes(first);
        var blocker = directory.resolve("not-a-directory");
        Files.writeString(blocker, "blocked");
        var destinations = new LinkedHashMap<String, Path>();
        destinations.put(SplitSettingsRegistry.CORE, first);
        destinations.put(SplitSettingsRegistry.TIME, blocker.resolve("time.toml"));
        assertThrows(java.io.IOException.class, () -> SplitSettingsStore.saveAll(destinations,
                Map.of("ae2craftingcore:badgeOpacity", "140"), SplitSettingsRegistry.Scope.CLIENT,
                new SplitSettingsRegistry()));
        assertArrayEquals(original, Files.readAllBytes(first));
        assertEquals("blocked", Files.readString(blocker));
    }

    @Test void invalidEstablishedValuesRemainRecoverableAndWireColorsStayStrict() throws Exception {
        var path = directory.resolve("core.toml");
        var registry = new SplitSettingsRegistry();
        Files.writeString(path, "badgeOpacity = bad\nbadgeColor = \"#abcdef\"\n");
        var original = Files.readAllBytes(path);
        var loaded = SplitSettingsStore.load(path, directory.resolve("legacy"), directory.resolve("common"),
                SplitSettingsRegistry.CORE, SplitSettingsRegistry.Scope.CLIENT, registry);
        assertEquals("#ABCDEF", loaded.values().get("ae2craftingcore:badgeColor"));
        assertTrue(loaded.invalidKeys().contains("ae2craftingcore:badgeOpacity"));
        SplitSettingsStore.save(path, loaded.values(), SplitSettingsRegistry.CORE,
                SplitSettingsRegistry.Scope.CLIENT, registry);
        try (var files = Files.list(directory)) {
            var backup = files.filter(file -> file.toString().endsWith(".bak")).findFirst().orElseThrow();
            assertArrayEquals(original, Files.readAllBytes(backup));
        }
        assertThrows(IllegalArgumentException.class, () -> registry.require("ae2craftingcore:badgeColor",
                SplitSettingsRegistry.Scope.CLIENT).validate("#AB\"CDEF"));
    }

    @Test void permissionAndRevisionAreIndependentOfClientSnapshotClaim() {
        assertEquals(CoreSettingsPolicy.Decision.DENIED, CoreSettingsPolicy.decide(false, 2, 2));
        assertEquals(CoreSettingsPolicy.Decision.STALE, CoreSettingsPolicy.decide(true, 3, 2));
        assertEquals(CoreSettingsPolicy.Decision.ACCEPT, CoreSettingsPolicy.decide(true, 3, 3));
    }
}
