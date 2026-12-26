package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.DebugHub;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.slf4j.LoggerFactory;

/** Debug-owned lifecycle, limits and ordinary-log failure fallback. */
public final class DebugRuntime {
    public static final String ID = "ae2craftingdebug";
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(ID);
    private static final String PROCESS = UUID.randomUUID().toString().replace("-", "");
    private static MinecraftServer server;
    private static Object clientConnection;
    private static volatile DebugWriter serverWriter;
    private static volatile DebugWriter clientWriter;
    private static boolean serverStarted;
    private static boolean clientStarted;
    private static boolean serverInstalled;
    private static boolean clientInstalled;
    private static boolean clientTerminated;
    private static boolean registered;

    private DebugRuntime() { }

    public static CraftingTrail clientTrail() {
        var writer = clientWriter;
        return writer == null ? null : writer.trail;
    }

    public static void describeCrash(net.minecraft.SystemReport report, Throwable cause) {
        var client = clientWriter;
        var serverSide = serverWriter;
        report.setDetail("AE2 Crafting Debug - recent client actions",
                client == null ? "no active session" : client.actions());
        report.setDetail("AE2 Crafting Debug - recent server actions",
                serverSide == null ? "no active session" : serverSide.actions());
        report.setDetail("AE2 Crafting Debug - likely origin (first non-JDK frame of cause)",
                DebugHistory.crashOrigin(cause, DebugEntrypoint::modId));
    }

    public static synchronized void register() {
        if (registered) return;
        var registry = CoreSettingsValues.REGISTRY;
        registry.registerAll(java.util.List.of(
                new SplitSettingsRegistry.Entry(ID + ":maxFileKiB", ID + ":diagnostics",
                        SplitSettingsRegistry.Scope.SERVER, SplitSettingsRegistry.Kind.INTEGER, "8192", 900,
                        4, 65536),
                new SplitSettingsRegistry.Entry(ID + ":retainedFiles", ID + ":diagnostics",
                        SplitSettingsRegistry.Scope.SERVER, SplitSettingsRegistry.Kind.INTEGER, "4", 901,
                        1, 20),
                new SplitSettingsRegistry.Entry(ID + ":clientMaxFileKiB", ID + ":diagnostics",
                        SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.INTEGER, "8192", 902,
                        4, 65536),
                new SplitSettingsRegistry.Entry(ID + ":clientRetainedFiles", ID + ":diagnostics",
                        SplitSettingsRegistry.Scope.CLIENT, SplitSettingsRegistry.Kind.INTEGER, "4", 903,
                        1, 20)));
        ServerOptionsRuntime.registerCoreOwner(ID);
        registered = true;
    }

    public static synchronized void serverTick(MinecraftServer current, Path gameRoot) {
        if (server != current) {
            stopServer();
            server = current;
        }
        if (ServerOptionsRuntime.server() != current) return;
        if (!serverStarted) {
            serverStarted = true;
            serverWriter = open(gameRoot, DebugEvent.Side.SERVER,
                    ServerOptionsRuntime.coreValues(), false);
        }
        if (serverInstalled && serverWriter.failed()) {
            DebugHub.close(DebugEvent.Side.SERVER);
            serverInstalled = false;
        }
        if (!serverInstalled && serverWriter != null && serverWriter.ready() && !serverWriter.failed()) {
            serverInstalled = true;
            DebugHub.install(DebugEvent.Side.SERVER, serverWriter::submit);
            DebugHub.installContextSender((player, token, requestSession, requestSequence) ->
                    com.ctux.split.debug.net.DebugContextNetwork.send(
                            (net.minecraft.server.level.ServerPlayer) player, token,
                            requestSession, requestSequence));
            try { startup(DebugEvent.Side.SERVER); }
            catch (RuntimeException error) { LOG.warn("Debug startup diagnostics unavailable: {}",
                    error.getClass().getSimpleName()); }
        }
    }

    public static synchronized void stopServer() {
        DebugHub.emit(DebugEvent.Side.SERVER, () -> DebugEvent.of(DebugEvent.Side.SERVER,
                DebugEvent.Module.DEBUG, DebugEvent.Kind.SESSION_CLOSED, null, null,
                DebugEvent.Outcome.COMPLETED));
        DebugHub.close(DebugEvent.Side.SERVER);
        try { if (serverWriter != null) serverWriter.close(); }
        catch (RuntimeException error) { LOG.warn("Debug server close unavailable: {}",
                error.getClass().getSimpleName()); }
        serverWriter = null;
        server = null;
        serverStarted = false;
        serverInstalled = false;
    }

    /** Invoked only from a client-only bootstrap after Core's client settings are initialized. */
    public static synchronized void clientTick(Path gameRoot, Object connection, Map<String, String> local) {
        if (clientTerminated) return;
        if (connection == null) {
            if (clientStarted || clientWriter != null) stopClient();
            return;
        }
        if (clientConnection != connection || !clientStarted) {
            stopClient();
            clientConnection = connection;
            if (!local.containsKey(ID + ":clientMaxFileKiB")) return;
            clientStarted = true;
            clientWriter = open(gameRoot, DebugEvent.Side.CLIENT, local, true);
        }
        if (clientInstalled && clientWriter.failed()) {
            DebugHub.close(DebugEvent.Side.CLIENT);
            clientInstalled = false;
        }
        if (!clientInstalled && clientWriter != null && clientWriter.ready() && !clientWriter.failed()) {
            clientInstalled = true;
            DebugHub.install(DebugEvent.Side.CLIENT, clientWriter::submit);
            try { startup(DebugEvent.Side.CLIENT); }
            catch (RuntimeException error) { LOG.warn("Debug startup diagnostics unavailable: {}",
                    error.getClass().getSimpleName()); }
        }
    }

    public static synchronized void stopClient() {
        DebugHub.emit(DebugEvent.Side.CLIENT, () -> DebugEvent.of(DebugEvent.Side.CLIENT,
                DebugEvent.Module.DEBUG, DebugEvent.Kind.SESSION_CLOSED, null, null,
                DebugEvent.Outcome.COMPLETED));
        DebugHub.close(DebugEvent.Side.CLIENT);
        try { if (clientWriter != null) clientWriter.close(); }
        catch (RuntimeException error) { LOG.warn("Debug client close unavailable: {}",
                error.getClass().getSimpleName()); }
        clientWriter = null;
        clientConnection = null;
        clientStarted = false;
        clientInstalled = false;
    }

    /** A terminal game shutdown must not be followed by another client tick opening a writer. */
    public static synchronized void shutdownClient() {
        clientTerminated = true;
        stopClient();
    }

    private static DebugWriter open(Path gameRoot, DebugEvent.Side side,
            Map<String, String> values, boolean client) {
        try {
            return new DebugWriter(gameRoot.resolve("logs/ae2-crafting"), limits(values, client), side, PROCESS,
                    warning -> LOG.warn("{}", warning));
        } catch (Exception error) {
            LOG.warn("Debug writer unavailable: {}", error.getClass().getSimpleName());
            return null;
        }
    }

    private static void startup(DebugEvent.Side side) {
        for (var id : new String[] { "ae2craftingcore", "ae2craftingtime", "ae2issuesmonitor",
                "ae2craftingguide", ID, "ae2", "minecraft" }) {
            String version = com.ctux.ae2craftingtime.integration.IntegrationPlatform.version(id);
            DebugHub.emit(side, () -> DebugEvent.of(side, DebugEvent.Module.DEBUG,
                    DebugEvent.Kind.CAPABILITY, null, "ae2craftingdebug:module/" + id,
                    version == null ? DebugEvent.Outcome.MISSING : DebugEvent.Outcome.AVAILABLE));
            if (version == null) continue;
            String versionToken = version.toLowerCase(java.util.Locale.ROOT)
                    .replaceAll("[^a-z0-9._-]", "_");
            if (versionToken.length() > 40) versionToken = versionToken.substring(0, 40);
            String resource = DebugEvent.safeResource("ae2craftingdebug:version/" + id + "/" + versionToken);
            DebugHub.emit(side, () -> DebugEvent.of(side, DebugEvent.Module.DEBUG,
                    DebugEvent.Kind.STARTUP, null, resource, DebugEvent.Outcome.AVAILABLE));
        }
        for (var decision : com.ctux.ae2craftingtime.integration.CoreIntegrationMixinPlugin.snapshot().values()) {
            com.ctux.ae2craftingtime.integration.CoreIntegrationMixinPlugin
                    .reportDiagnosticDecision(side, decision, false);
        }
    }

    private static DebugLimits limits(Map<String, String> values, boolean client) {
        String sizeKey = ID + (client ? ":clientMaxFileKiB" : ":maxFileKiB");
        String filesKey = ID + (client ? ":clientRetainedFiles" : ":retainedFiles");
        return new DebugLimits(Integer.parseInt(values.getOrDefault(sizeKey, "8192")),
                Integer.parseInt(values.getOrDefault(filesKey, "4")));
    }
}
