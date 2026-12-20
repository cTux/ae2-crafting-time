package com.ctux.monitor;

import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;

/** Driver-only observation at the actual targeted packet send, after authorization. */
final class MonitorHighlightBoundary {
    static void record(ServerPlayer player, MonitorHighlightPacket packet) {
        if ("monitor-engine".equals(System.getProperty("ae2craftingtime.test.scenario")) &&
                Boolean.getBoolean("ae2issuesmonitor.test.boundary"))
            LoggerFactory.getLogger("ae2issuesmonitor").info(
                    "MONITOR_HIGHLIGHT SEND recipient={} network={} positions={} output={}",
                    player.getUUID(), packet.networkId(), packet.positions().size(), packet.outputId());
    }
}
