package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.ProfileKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Optional legacy Time delivery hook. Core never sends packets or warnings. */
public final class CorePresentationSink {
    public interface Delivery {
        void tick(Object scope, IGrid grid, Object logic, long tick, MinecraftServer server,
                CoreIssueObservation.Snapshot snapshot);
        void clearKey(Object scope, ProfileKey key, MinecraftServer server);
        void clearScope(Object scope, MinecraftServer server);
        void clearAll();
        default void settingsChanged(MinecraftServer server) { }
        void clearWarnings(Object scope);
        void clearAllWarnings();
        void resync(ServerPlayer player);
    }

    private static final Delivery NOOP = new Delivery() {
        public void tick(Object scope, IGrid grid, Object logic, long tick, MinecraftServer server,
                CoreIssueObservation.Snapshot snapshot) { }
        public void clearKey(Object scope, ProfileKey key, MinecraftServer server) { }
        public void clearScope(Object scope, MinecraftServer server) { }
        public void clearAll() { }
        public void clearWarnings(Object scope) { }
        public void clearAllWarnings() { }
        public void resync(ServerPlayer player) { }
    };
    private static Delivery delivery = NOOP;

    public static void install(Delivery value) { delivery = value; }
    public static void reset() { delivery = NOOP; }
    public static void tick(Object scope, IGrid grid, Object logic, long tick, MinecraftServer server,
            CoreIssueObservation.Snapshot snapshot) {
        delivery.tick(scope, grid, logic, tick, server, snapshot);
    }
    public static void clearKey(Object scope, ProfileKey key, MinecraftServer server) {
        delivery.clearKey(scope, key, server);
    }
    public static void clearScope(Object scope, MinecraftServer server) {
        delivery.clearScope(scope, server);
    }
    public static void clearAll() { delivery.clearAll(); }
    public static void settingsChanged(MinecraftServer server) { delivery.settingsChanged(server); }
    public static void clearWarnings(Object scope) { delivery.clearWarnings(scope); }
    public static void clearAllWarnings() { delivery.clearAllWarnings(); }
    public static void resync(ServerPlayer player) { delivery.resync(player); }

    private CorePresentationSink() { }
}
