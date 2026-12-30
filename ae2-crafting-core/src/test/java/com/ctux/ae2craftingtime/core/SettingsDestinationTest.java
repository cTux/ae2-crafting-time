package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsDestinationTest {
    @TempDir Path directory;

    @Test
    void bareFilenamesUseTheDestinationFileSystem() throws IOException {
        // Give relative paths a private working directory without changing the test JVM's cwd.
        try (var fs =
                FileSystems.newFileSystem(
                        directory.resolve("settings.zip"), Map.of("create", "true"))) {
            assertNull(fs.getPath("client.toml").getParent());
            assertThrows(
                    IOException.class,
                    () -> ClientConfigFile.save(fs.getPath("/"), new ClientConfig()));
            roundTrip(
                    fs.getPath("client.toml"), fs.getPath("server.toml"), fs.getPath("split.toml"));
        }
    }

    @Test
    void nestedDestinationsCreateMissingDirectories() throws IOException {
        var nested = directory.resolve("new/config");
        roundTrip(
                nested.resolve("client.toml"),
                nested.resolve("server.toml"),
                nested.resolve("split.toml"));
    }

    private static void roundTrip(Path client, Path server, Path split) throws IOException {
        var legacy = client.resolveSibling("legacy.toml");
        var clientConfig = new ClientConfig();
        clientConfig.setBadgeOpacity(139);
        ClientConfigFile.save(client, clientConfig);
        assertEquals(139, ClientConfigFile.load(client, legacy).badgeOpacity());

        var serverConfig = new ServerConfig();
        serverConfig.setMaxSamples(27);
        ServerConfigFile.save(server, serverConfig);
        assertEquals(27, ServerConfigFile.load(server, legacy).maxSamples());

        var registry = new SplitSettingsRegistry();
        var owner = SplitSettingsRegistry.CORE;
        var scope = SplitSettingsRegistry.Scope.CLIENT;
        var key = owner + ":badgeOpacity";
        SplitSettingsStore.save(split, Map.of(key, "201"), owner, scope, registry);
        var loaded = SplitSettingsStore.load(split, legacy, legacy, owner, scope, registry);
        assertEquals("201", loaded.values().get(key));
    }

    @Test
    void failedReplacementLeavesNoTemporaryFile() throws IOException {
        var occupied = Files.createDirectory(directory.resolve("occupied.toml"));
        var original = Files.writeString(occupied.resolve("keep"), "original");
        assertThrows(IOException.class, () -> ClientConfigFile.save(occupied, new ClientConfig()));
        assertThrows(
                IOException.class,
                () ->
                        SplitSettingsStore.save(
                                occupied,
                                Map.of(),
                                SplitSettingsRegistry.CORE,
                                SplitSettingsRegistry.Scope.CLIENT,
                                new SplitSettingsRegistry()));
        assertEquals("original", Files.readString(original));
        try (var files = Files.list(directory)) {
            assertEquals(List.of(occupied), files.toList());
        }
    }
}
