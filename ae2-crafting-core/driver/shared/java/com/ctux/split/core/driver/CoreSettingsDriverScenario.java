package com.ctux.split.core.driver;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.core.SplitSettingsStore;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** Server-thread settings checks on the same marked disposable world. */
final class CoreSettingsDriverScenario {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingcoredriver");
    private static final Set<String> CASES = Set.of("migration-first", "migration-repeat",
            "configure-base", "configure-contributor", "configure-missing", "operator",
            "nonoperator", "stale", "rejected", "timeout", "no-server");
    private static int started;

    static boolean valid(String name, String stage) {
        return CASES.contains(name) && (name.equals("migration-first") ? "first".equals(stage)
                : name.equals("migration-repeat") ? "second".equals(stage) : "single".equals(stage));
    }

    static boolean tick(MinecraftServer server, String name, String stage) {
        var config = ServerOptionsRuntime.current();
        var path = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/ae2craftingcore-server.toml");
        if (!Files.isRegularFile(path)) throw new IllegalStateException("Core settings destination missing");
        if (name.startsWith("migration-")) {
            if (config.maxSamples() != (name.equals("migration-first") ? 17 : 18)
                    || !config.features().enabled(OptionFeature.ISSUE_HISTORY))
                throw new IllegalStateException("M1 server values did not migrate");
            var legacy = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/ae2craftingtime-server.toml");
            if (!Files.isRegularFile(legacy) || Files.notExists(path.resolveSibling(
                    "ae2craftingcore-server.toml.m5-migrated")))
                throw new IllegalStateException("Core server migration evidence missing");
        }
        var player = server.getPlayerList().getPlayers().stream().findFirst().orElse(null);
        if (player == null) return false;
        if (started == 0) started = server.getTickCount();
        if (name.equals("nonoperator") && ServerOptionsRuntime.coreEditable(player))
            throw new IllegalStateException("nonoperator case has operator authority");
        if (name.equals("operator") && !ServerOptionsRuntime.coreEditable(player))
            throw new IllegalStateException("operator case lacks level 4 authority");
        if (name.equals("migration-first") && server.getTickCount() == started + 10) {
            try {
                var edited = new java.util.LinkedHashMap<>(CoreSettingsValues.server(config));
                edited.put("ae2craftingcore:maxSamples", "18");
                SplitSettingsStore.save(path, edited, SplitSettingsRegistry.CORE,
                        SplitSettingsRegistry.Scope.SERVER, CoreSettingsValues.REGISTRY);
            } catch (java.io.IOException error) { throw new IllegalStateException("server edit failed", error); }
        }
        if (name.equals("rejected") && server.getTickCount() == started + 10) {
            var before = CoreSettingsValues.server(config);
            var malformed = new byte[CoreSettingsWire.MAX_BYTES + 1];
            ServerOptionsRuntime.coreMessage(player, malformed);
            if (!before.equals(CoreSettingsValues.server(ServerOptionsRuntime.current())))
                throw new IllegalStateException("malformed packet changed Core settings");
            LOG.info("CORE_SETTINGS MALFORMED_REJECTED case={}", name);
        }
        if (server.getTickCount() - started < 40) return false;
        LOG.info("CORE_SETTINGS SERVER_PASS case={} stage={} maxSamples={} issueHistory={} operator={}",
                name, stage, config.maxSamples(), config.features().enabled(OptionFeature.ISSUE_HISTORY),
                ServerOptionsRuntime.coreEditable(player));
        return true;
    }
    private CoreSettingsDriverScenario() { }
}
