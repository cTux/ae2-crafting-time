package com.ctux.split.core.client;

import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.core.SplitSettingsStore;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.LoggerFactory;

/** Client-only settings state, never loaded by Core's dedicated bootstrap. */
public final class CoreClientSettings {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ae2craftingcore");
    private static Path directory;
    private static Map<String, String> local = Map.of();
    private static CoreSettingsWire.Message snapshot;
    private static Object connection;
    private static long snapshotSequence;
    private static int requestCooldown;
    private static Consumer<byte[]> sender = bytes -> { };
    private static BooleanSupplier channel = () -> false;
    private static final java.util.Set<String> OWNERS = new java.util.LinkedHashSet<>(
            java.util.Set.of(SplitSettingsRegistry.CORE));

    public static void registerContributor(SplitSettingsRegistry.Entry entry) {
        registerContributors(java.util.List.of(entry));
    }
    /** Register an owner's complete schema together before importing its first file. */
    public static synchronized void registerContributors(java.util.Collection<SplitSettingsRegistry.Entry> entries) {
        var owners = new java.util.LinkedHashSet<String>();
        var batch = java.util.List.copyOf(entries);
        CoreSettingsValues.REGISTRY.registerAll(batch);
        for (var entry : batch) {
            OWNERS.add(entry.owner());
            owners.add(entry.owner());
        }
        if (directory != null) for (var owner : owners) loadOwner(owner);
    }
    public static synchronized java.util.Set<String> owners() {
        return java.util.Collections.unmodifiableSet(new java.util.LinkedHashSet<>(OWNERS));
    }
    public static synchronized java.util.Set<String> serverOwners() {
        if (snapshot == null) return java.util.Set.of(SplitSettingsRegistry.CORE);
        var result = new java.util.HashSet<String>();
        for (var id : snapshot.values().keySet()) {
            var owner = id.substring(0, id.indexOf(':'));
            if (OWNERS.contains(owner)) result.add(owner);
        }
        return java.util.Set.copyOf(result);
    }

    public static synchronized void activateOwner(String owner) {
        if (owner == null || !owner.matches("[a-z0-9_]+")
                || (CoreSettingsValues.REGISTRY.visible(java.util.Set.of(owner),
                        SplitSettingsRegistry.Scope.CLIENT).isEmpty()
                    && CoreSettingsValues.REGISTRY.visible(java.util.Set.of(owner),
                        SplitSettingsRegistry.Scope.SERVER).isEmpty()))
            throw new IllegalArgumentException("owner has no registered settings");
        OWNERS.add(owner);
        if (directory != null) loadOwner(owner);
    }

    private static void loadOwner(String owner) {
        if (directory == null) return;
        try {
            var added = SplitSettingsStore.load(directory.resolve(owner + "-client.toml"),
                    directory.resolve("ae2craftingtime-client.toml"),
                    directory.resolve("ae2craftingtime-common.toml"), owner,
                    SplitSettingsRegistry.Scope.CLIENT, CoreSettingsValues.REGISTRY);
            if (!added.invalidKeys().isEmpty()) LOG.warn("Invalid {} client settings: {}", owner, added.invalidKeys());
            var merged = new LinkedHashMap<>(local);
            merged.putAll(added.values());
            local = Map.copyOf(merged);
        } catch (IOException error) { throw new IllegalStateException("Owner settings unavailable", error); }
    }

    public static synchronized void initialize(Path configDirectory, Consumer<byte[]> send, BooleanSupplier available) {
        directory = configDirectory;
        sender = send;
        channel = available;
        local = Map.of();
        loadOwner(SplitSettingsRegistry.CORE);
        for (var owner : java.util.List.copyOf(OWNERS))
            if (!owner.equals(SplitSettingsRegistry.CORE)) loadOwner(owner);
    }

    public static void tick() {
        var client = Minecraft.getInstance();
        Object current = client.getConnection();
        if (current != connection) {
            connection = current;
            snapshot = null;
            requestCooldown = 0;
        }
        if (current != null && snapshot == null && channel.getAsBoolean() && --requestCooldown <= 0) {
            request();
            requestCooldown = 100;
        }
    }

    public static boolean connected() {
        return connection != null && Minecraft.getInstance().getConnection() == connection
                && channel.getAsBoolean();
    }
    public static Object connectionIdentity() { return Minecraft.getInstance().getConnection(); }
    public static long snapshotSequence() { return snapshotSequence; }
    public static CoreSettingsWire.Message snapshot() { return connected() ? snapshot : null; }
    public static Map<String, String> local() { return local; }
    public static void receive(byte[] bytes) {
        try {
            if (!connected()) return;
            var permitted = new java.util.HashSet<>(owners());
            permitted.add(SplitSettingsRegistry.TIME);
            var received = CoreSettingsWire.decode(bytes, CoreSettingsWire.Action.SNAPSHOT,
                    CoreSettingsValues.REGISTRY, permitted);
            if (snapshot == null || received.revision() >= snapshot.revision()) {
                snapshot = received;
                snapshotSequence++;
            }
        } catch (IllegalArgumentException error) {
            com.ctux.ae2craftingtime.core.DebugHub.emit(
                    com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT, () ->
                    com.ctux.ae2craftingtime.core.DebugEvent.of(
                            com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT,
                            com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                            com.ctux.ae2craftingtime.core.DebugEvent.Kind.SYNC_FAILED,
                            null, "ae2craftingcore:settings", com.ctux.ae2craftingtime.core.DebugEvent.Outcome.REJECTED));
            LOG.warn("Ignored invalid Core settings snapshot", error);
        }
    }
    public static void receiveFrom(Object sourceConnection, byte[] bytes) {
        var listener = Minecraft.getInstance().getConnection();
        if (listener != null && listener.getConnection() == sourceConnection) receive(bytes);
    }

    public static void request() {
        if (connected()) sender.accept(CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.REQUEST, 0, false, 0, Map.of())));
    }

    public static void update(int revision, int requestId, Map<String, String> values) {
        if (!connected()) throw new IllegalStateException("No Core settings channel");
        sender.accept(CoreSettingsWire.encode(new CoreSettingsWire.Message(
                CoreSettingsWire.Action.UPDATE, revision, false, requestId, values)));
    }

    public static void saveLocal(Map<String, String> values) throws IOException {
        var installed = owners();
        for (var entry : CoreSettingsValues.REGISTRY.visible(installed, SplitSettingsRegistry.Scope.CLIENT))
            entry.validate(values.getOrDefault(entry.id(), entry.defaultValue()));
        var destinations = new LinkedHashMap<String, Path>();
        for (var owner : installed) destinations.put(owner, directory.resolve(owner + "-client.toml"));
        SplitSettingsStore.saveAll(destinations, values, SplitSettingsRegistry.Scope.CLIENT,
                CoreSettingsValues.REGISTRY);
        local = Map.copyOf(new LinkedHashMap<>(values));
    }

    public static Screen configure(Screen parent) { return new CoreConfigureScreen(parent); }
    private CoreClientSettings() { }
}
