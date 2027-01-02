package com.ctux.backport.core;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ServerConfig;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry.Scope;
import com.ctux.ae2craftingtime.core.SplitSettingsStore;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.apache.logging.log4j.LogManager;

public final class Settings {
    private static volatile MinecraftServer active;

    public static boolean onServerThread() {
        MinecraftServer server = active;
        return server != null && server.isSameThread();
    }

    public static void stop(MinecraftServer server) {
        if (server != active) return;
        com.ctux.ae2craftingtime.api.ExternalCpuProfiling.stop();
        active = null;
    }

    private static ServerConfig current = new ServerConfig();
    private static boolean time;
    private static Path config;
    private static Path world;
    private static int revision, clientVersion;

    public static int clientVersion() {
        return clientVersion;
    }

    public static java.util.Set<String> owners() {
        return paths(config, Scope.CLIENT).keySet();
    }

    public static int revision() {
        return revision;
    }

    public static synchronized void update(Map<String, String> values) throws IOException {
        ServerConfig candidate = CoreSettingsValues.server(values);
        SplitSettingsStore.saveAll(
                paths(world, Scope.SERVER), values, Scope.SERVER, CoreSettingsValues.REGISTRY);
        current = candidate;
        revision++;
    }

    private Settings() {}

    public static void initialize(Path directory, boolean timeInstalled) {
        config = directory;
        time = timeInstalled;
    }

    public static ServerConfig server() {
        return current;
    }

    public static boolean enabled(OptionFeature option) {
        return current.features().enabled(option);
    }

    public static void start(MinecraftServer server) {
        active = server;
        world = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig");
        revision = 0;
        current = CoreSettingsValues.server(load(world, Scope.SERVER));
    }

    public static Map<String, String> client() {
        return load(config, Scope.CLIENT);
    }

    private static Map<String, Path> paths(Path folder, Scope scope) {
        String suffix = scope == Scope.CLIENT ? "-client.toml" : "-server.toml";
        Map<String, Path> paths = new LinkedHashMap<>();
        paths.put(SplitSettingsRegistry.CORE, folder.resolve(SplitSettingsRegistry.CORE + suffix));
        if (time)
            paths.put(
                    SplitSettingsRegistry.TIME,
                    folder.resolve(SplitSettingsRegistry.TIME + suffix));
        return paths;
    }

    private static Map<String, String> load(Path folder, Scope scope) {
        Map<String, String> values = new LinkedHashMap<>();
        try {
            for (var entry : paths(folder, scope).entrySet()) {
                var result =
                        SplitSettingsStore.load(
                                entry.getValue(),
                                entry.getValue(),
                                config.resolve("ae2craftingtime-common.toml"),
                                entry.getKey(),
                                scope,
                                CoreSettingsValues.REGISTRY);
                values.putAll(result.values());
                if (!result.invalidKeys().isEmpty())
                    LogManager.getLogger("ae2craftingcore")
                            .warn(
                                    "Invalid settings in {}: {}",
                                    entry.getValue(),
                                    result.invalidKeys());
            }
            return values;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read crafting settings in " + folder, e);
        }
    }

    public static void saveClient(Map<String, String> values) throws IOException {
        SplitSettingsStore.saveAll(
                paths(config, Scope.CLIENT), values, Scope.CLIENT, CoreSettingsValues.REGISTRY);
        clientVersion++;
    }
}
