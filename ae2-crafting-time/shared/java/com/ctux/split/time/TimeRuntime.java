package com.ctux.split.time;

import com.ctux.ae2craftingtime.core.SplitSettingsRegistry;
import com.ctux.ae2craftingtime.mc1201.CorePresentationSink;
import com.ctux.ae2craftingtime.mc1201.CpuTtcRequestHandler;
import com.ctux.ae2craftingtime.mc1201.DelayedNotificationServer;
import com.ctux.ae2craftingtime.mc1201.ServerOptionsRuntime;
import com.ctux.ae2craftingtime.mc1201.StatsChatServer;
import com.ctux.ae2craftingtime.mc1201.StatsRequestHandler;
import com.ctux.ae2craftingtime.mc1201.WarningPreferenceServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Time lifecycle. Core keeps world loading, collection and persistence. */
public final class TimeRuntime {
    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger("ae2craftingtime");

    public static void register() {
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.required(
                "config-registration",
                () -> ServerOptionsRuntime.registerCoreOwner(SplitSettingsRegistry.TIME));
        LOG.info("TIME_ENGINE owner_registered owner={}", SplitSettingsRegistry.TIME);
    }

    public static void prepareWorld() {
        DelayedNotificationServer.clearAll();
        com.ctux.ae2craftingtime.mc1201.BlockReasonNotifier.clearAll();
        DelayedNotificationServer.installAsLegacySink();
        LOG.info("TIME_ENGINE warning_sink_installed");
    }

    public static void commandRegistered() {
        LOG.info("TIME_ENGINE locate_command_registered");
    }

    public static void configured() {
        com.ctux.ae2craftingtime.mc1201.TimeIntegrationLog.configuration();
        LOG.info(
                "TIME_ENGINE settings warning_enabled={} suspension_enabled={}",
                ServerOptionsRuntime.enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.NOTIFY_ON_DELAYED),
                ServerOptionsRuntime.enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.CRAFTING_SUSPENSION));
    }

    public static void tick(MinecraftServer server) {
        DelayedNotificationServer.flush(server);
    }

    public static void logout(ServerPlayer player) {
        CpuTtcRequestHandler.clear(player.getUUID());
        StatsRequestHandler.clear(player.getUUID());
        StatsChatServer.clear(player.getUUID());
        WarningPreferenceServer.clear(player);
    }

    public static void login(ServerPlayer player) {
        CorePresentationSink.resync(player);
    }

    public static void stopping() {
        CpuTtcRequestHandler.clear();
        StatsRequestHandler.clear();
        StatsChatServer.clear();
        WarningPreferenceServer.clearAll();
        DelayedNotificationServer.clearAll();
        com.ctux.ae2craftingtime.mc1201.BlockReasonNotifier.clearAll();
    }

    public static void stopped() {
        CorePresentationSink.reset();
    }

    private TimeRuntime() {}
}
