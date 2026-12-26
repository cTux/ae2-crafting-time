package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

class SwitchPersistenceTest {
    @TempDir Path directory;

    @TestFactory Stream<DynamicTest> everySwitchSurvivesMigrationAndIndependentEdits() {
        return Arrays.stream(OptionFeature.values()).map(feature ->
                DynamicTest.dynamicTest(feature.owner() + "/" + feature.key(), () -> verify(feature)));
    }

    private void verify(OptionFeature feature) throws IOException {
        var registry = new SplitSettingsRegistry();
        var owner = SplitSettingsRegistry.ownerOf(feature);
        var scope = SplitSettingsRegistry.Scope.valueOf(feature.owner().name());
        var id = owner + ":" + feature.key();
        var root = directory.resolve(feature.name());
        var common = root.resolve("common.toml");
        var legacy = root.resolve("ae2craftingtime.toml");
        var file = root.resolve(owner + ".toml");
        var clean = SplitSettingsStore.load(root.resolve("clean.toml"), legacy, common, owner, scope, registry);
        var initial = new FeatureOptions(feature.owner()).enabled(feature);
        assertEquals(Boolean.toString(initial), clean.values().get(id));

        // Give every sibling a non-default value so a reset cannot pass unnoticed.
        var expected = new LinkedHashMap<>(clean.values());
        var source = new StringBuilder();
        for (var entry : registry.visible(Set.of(owner), scope)) {
            if (entry.kind() != SplitSettingsRegistry.Kind.BOOLEAN) continue;
            var changed = Boolean.toString(!Boolean.parseBoolean(entry.defaultValue()));
            expected.put(entry.id(), changed);
            source.append(entry.key()).append(" = ").append(changed).append('\n');
        }
        Files.writeString(legacy, source);
        var migrated = SplitSettingsStore.load(file, legacy, common, owner, scope, registry);
        assertTrue(migrated.imported());
        assertEquals(expected, migrated.values());
        for (var value : List.of("false", "true")) {
            expected.put(id, value);
            SplitSettingsStore.save(file, expected, owner, scope, registry);
            var reopened = SplitSettingsStore.load(file, legacy, common, owner, scope, registry);
            assertFalse(reopened.imported());
            assertTrue(reopened.invalidKeys().isEmpty());
            assertEquals(expected, reopened.values());
        }

        Files.writeString(file, Files.readString(file).replaceFirst("(?m)^" + feature.key() + " = true$",
                feature.key() + " = invalid"));
        var recovered = SplitSettingsStore.load(file, legacy, common, owner, scope, registry);
        assertEquals(List.of(id), recovered.invalidKeys());
        expected.put(id, Boolean.toString(initial));
        assertEquals(expected, recovered.values());
    }
}
