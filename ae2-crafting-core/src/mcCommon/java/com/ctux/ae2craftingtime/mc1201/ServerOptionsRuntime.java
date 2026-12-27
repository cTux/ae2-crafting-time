package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.CoreFilterPolicy;
import com.ctux.ae2craftingtime.core.ServerConfig;
import com.ctux.ae2craftingtime.core.ServerConfigFile;
import com.ctux.ae2craftingtime.core.ServerOptionsWire;
import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsPolicy;
import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.core.SplitSettingsStore;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

/** The logical server owns the effective values for one world. */
public final class ServerOptionsRuntime {
    private static ServerConfig current = new ServerConfig();
    private static Path file;
    private static MinecraftServer activeServer;
    private static int revision;
    private static boolean splitCore;
    private static boolean coreOwnership;
    /** Set by the split bootstrap before any engine class is initialized. */
    public static void enableCoreOwnership() { coreOwnership = true; }
    public static boolean coreOwnership() { return coreOwnership; }
    private static final java.util.Set<String> splitOwners = new java.util.LinkedHashSet<>(
            java.util.Set.of(SplitSettingsRegistry.CORE));
    private static java.util.Map<String, String> splitValues = java.util.Map.of();

    /** A loaded split owner registers before the server loads its world settings. */
    public static synchronized void registerCoreOwner(String owner) {
        if (owner == null || !owner.matches("[a-z0-9_]+")
                || CoreSettingsValues.REGISTRY.visible(java.util.Set.of(owner),
                        SplitSettingsRegistry.Scope.SERVER).isEmpty())
            throw new IllegalArgumentException("owner has no registered server settings");
        if (activeServer != null) throw new IllegalStateException("register settings before server start");
        splitOwners.add(owner);
    }

    public static void initialize(MinecraftServer server, Path legacyFile) {
        splitCore = false;
        activeServer = server;
        file = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/ae2craftingtime-server.toml");
        revision = 0;
        try {
            current = ServerConfigFile.load(file, legacyFile);
        } catch (IOException error) {
            LoggerFactory.getLogger("ae2craftingtime").warn("Could not read server options; using defaults", error);
            current = new ServerConfig();
        }
    }

    public static synchronized void initializeCore(MinecraftServer server, Path commonFile) {
        activeServer = server;
        splitCore = true;
        revision = 0;
        file = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/ae2craftingcore-server.toml");
        var legacy = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/ae2craftingtime-server.toml");
        try {
            var loaded = SplitSettingsStore.load(file, legacy, commonFile, SplitSettingsRegistry.CORE,
                    SplitSettingsRegistry.Scope.SERVER, CoreSettingsValues.REGISTRY);
            var merged = new java.util.LinkedHashMap<>(loaded.values());
            for (var owner : splitOwners) {
                if (owner.equals(SplitSettingsRegistry.CORE)) continue;
                var destination = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/" + owner + "-server.toml");
                var contributed = SplitSettingsStore.load(destination, legacy, commonFile, owner,
                        SplitSettingsRegistry.Scope.SERVER, CoreSettingsValues.REGISTRY);
                merged.putAll(contributed.values());
                if (!contributed.invalidKeys().isEmpty()) LoggerFactory.getLogger("ae2craftingcore")
                        .warn("Invalid {} server settings: {}", owner, contributed.invalidKeys());
            }
            splitValues = java.util.Map.copyOf(merged);
            current = CoreSettingsValues.server(splitValues);
            if (!loaded.invalidKeys().isEmpty())
                LoggerFactory.getLogger("ae2craftingcore").warn("Invalid imported Core settings: {}", loaded.invalidKeys());
        } catch (IOException error) {
            LoggerFactory.getLogger("ae2craftingcore").error("Could not load Core server settings", error);
            throw new IllegalStateException("Core settings source is not safely readable", error);
        }
    }

    /** Owner-specific values for registered server contributions; immutable and world-scoped. */
    public static java.util.Map<String, String> coreValues() { return splitValues; }
    /** Current revision for an authenticated in-process server update. */
    public static int coreRevision() { return revision; }
    public static ServerConfig current() { return current; }
    public static boolean coreEditable(ServerPlayer player) {
        return splitCore && activeServer != null && ServerOptionsPermission.canEdit(activeServer, player);
    }
    public static MinecraftServer server() { return activeServer; }

    public static boolean enabled(OptionFeature feature) { return current.features().enabled(feature); }

    public static boolean scopeEnabled(Object scope) {
        if (scope == null) return true;
        return CoreFilterPolicy.scopeEnabled(scope.getClass().getName(), current.features());
    }

    public static boolean keyEnabled(appeng.api.stacks.AEKey key) {
        return key == null || CoreFilterPolicy.keyEnabled(key.getClass().getName(), current.features());
    }

    public static void sendTo(ServerPlayer player) {
        if (splitCore) {
            sendCoreTo(player);
            return;
        }
        CoreOptionsDelivery.send(player,
                new ServerOptionsWire.Snapshot(revision, ServerOptionsPermission.canEdit(activeServer, player), current));
    }

    public static void sendCoreTo(ServerPlayer player) {
        sendCoreTo(player, 0);
    }

    private static void sendCoreTo(ServerPlayer player, int requestId) {
        if (!splitCore || activeServer == null || player == null) return;
        CoreSettingsDelivery.send(player, CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.SNAPSHOT, revision,
                ServerOptionsPermission.canEdit(activeServer, player), requestId,
                splitValues)));
    }

    public static void coreMessage(ServerPlayer sender, byte[] bytes) {
        if (!splitCore || sender == null || activeServer == null || !activeServer.isSameThread()
                || sender.level().getServer() != activeServer
                || activeServer.getPlayerList().getPlayer(sender.getUUID()) != sender) return;
        try {
            if (bytes == null || bytes.length < 6) throw new IllegalArgumentException("short Core settings packet");
            var action = bytes[5] == 0 ? CoreSettingsWire.Action.REQUEST : CoreSettingsWire.Action.UPDATE;
            var message = CoreSettingsWire.decode(bytes, action, CoreSettingsValues.REGISTRY, splitOwners);
            if (action == CoreSettingsWire.Action.REQUEST) {
                com.ctux.ae2craftingtime.core.DebugHub.emit(
                        com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER, () ->
                        com.ctux.ae2craftingtime.core.DebugEvent.of(
                                com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                                com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                                com.ctux.ae2craftingtime.core.DebugEvent.Kind.REQUEST_SENT,
                                null, "ae2craftingcore:settings", com.ctux.ae2craftingtime.core.DebugEvent.Outcome.ACCEPTED));
                LoggerFactory.getLogger("ae2craftingcore").info("CORE_SETTINGS snapshot request player={} revision={}",
                        sender.getUUID(), revision);
                sendCoreTo(sender);
                return;
            }
            var decision = CoreSettingsPolicy.decide(ServerOptionsPermission.canEdit(activeServer, sender),
                    revision, message.revision());
            if (decision != CoreSettingsPolicy.Decision.ACCEPT) {
                com.ctux.ae2craftingtime.core.DebugHub.emit(
                        com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER, () ->
                        com.ctux.ae2craftingtime.core.DebugEvent.of(
                                com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                                com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                                com.ctux.ae2craftingtime.core.DebugEvent.Kind.CONFIG_REJECTED,
                                null, "ae2craftingcore:settings",
                                decision == CoreSettingsPolicy.Decision.STALE ?
                                        com.ctux.ae2craftingtime.core.DebugEvent.Outcome.STALE :
                                        com.ctux.ae2craftingtime.core.DebugEvent.Outcome.DENIED));
                LoggerFactory.getLogger("ae2craftingcore").info(
                        "CORE_SETTINGS rejected player={} request={} stale={} authorized={}",
                        sender.getUUID(), message.requestId(), decision == CoreSettingsPolicy.Decision.STALE,
                        decision != CoreSettingsPolicy.Decision.DENIED);
                sendCoreTo(sender, message.requestId());
                return;
            }
            var next = CoreSettingsValues.server(message.values());
            var destinations = new java.util.LinkedHashMap<String, Path>();
            for (var owner : splitOwners) destinations.put(owner, activeServer.getWorldPath(LevelResource.ROOT)
                    .resolve("serverconfig/" + owner + "-server.toml"));
            SplitSettingsStore.saveAll(destinations, message.values(), SplitSettingsRegistry.Scope.SERVER,
                    CoreSettingsValues.REGISTRY);
            for (var feature : new OptionFeature[] { OptionFeature.PROFILING, OptionFeature.ADVANCED_AE,
                    OptionFeature.NEO_ECO, OptionFeature.AE2_LIGHTNING_TECH, OptionFeature.DATA_ENERGISTICS_TRINITY }) {
                if (current.features().enabled(feature) && !next.features().enabled(feature))
                    ProfilerBridge.disabled(feature);
            }
            current = next;
            splitValues = java.util.Map.copyOf(message.values());
            ProfilerBridge.clearChanceEvidence();
            ProfilerBridge.configure(current);
            revision++;
            CorePresentationSink.settingsChanged(activeServer);
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER, () ->
                    com.ctux.ae2craftingtime.core.DebugEvent.of(
                            com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                            com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                            com.ctux.ae2craftingtime.core.DebugEvent.Kind.CONFIG_ACCEPTED,
                            null, "ae2craftingcore:settings", com.ctux.ae2craftingtime.core.DebugEvent.Outcome.ACCEPTED));
            LoggerFactory.getLogger("ae2craftingcore").info(
                    "CORE_SETTINGS accepted player={} request={} revision={}",
                    sender.getUUID(), message.requestId(), revision);
            for (var player : activeServer.getPlayerList().getPlayers())
                sendCoreTo(player, player == sender ? message.requestId() : 0);
        } catch (IllegalArgumentException | IOException error) {
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER, () ->
                    com.ctux.ae2craftingtime.core.DebugEvent.of(
                            com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                            com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                            com.ctux.ae2craftingtime.core.DebugEvent.Kind.CONFIG_REJECTED,
                            null, "ae2craftingcore:settings", com.ctux.ae2craftingtime.core.DebugEvent.Outcome.REJECTED));
            LoggerFactory.getLogger("ae2craftingcore").warn("CORE_SETTINGS invalid update rejected", error);
            sendCoreTo(sender, CoreSettingsWire.requestIdHint(bytes));
        }
    }

    public static void accept(ServerPlayer sender, byte[] bytes) {
        if (splitCore || file == null || activeServer == null) return;
        if (!ServerOptionsPermission.canEdit(activeServer, sender)) {
            sendTo(sender);
            return;
        }
        try {
            var update = ServerOptionsWire.decode(bytes);
            if (update.editable() || update.revision() != revision) {
                sendTo(sender);
                return;
            }
            ServerConfigFile.save(file, update.config());
            for (var feature : new OptionFeature[] { OptionFeature.PROFILING, OptionFeature.ADVANCED_AE,
                    OptionFeature.NEO_ECO, OptionFeature.AE2_LIGHTNING_TECH,
                    OptionFeature.DATA_ENERGISTICS_TRINITY }) {
                if (current.features().enabled(feature) && !update.config().features().enabled(feature))
                    ProfilerBridge.disabled(feature);
            }
            current = update.config().copy();
            ProfilerBridge.clearChanceEvidence();
            ProfilerBridge.configure(current);
            revision++;
            CorePresentationSink.settingsChanged(activeServer);
            for (var player : activeServer.getPlayerList().getPlayers()) sendTo(player);
        } catch (IllegalArgumentException | IOException error) {
            LoggerFactory.getLogger("ae2craftingtime").warn("Rejected server options update", error);
            sendTo(sender);
        }
    }

    /** Clear world state. The loader installs the packet sender once per JVM. */
    public static void clear() {
        current = new ServerConfig();
        file = null;
        activeServer = null;
        revision = 0;
        splitCore = false;
        splitValues = java.util.Map.of();
    }

    private ServerOptionsRuntime() { }
}
