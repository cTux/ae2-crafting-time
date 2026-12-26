package com.ctux.split.debug.driver;

import com.ctux.monitor.MonitorHighlightClient;
import com.ctux.monitor.MonitorMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Loaded only for a graph with Monitor installed on the client. */
final class DebugDriverOptionalMonitorClient {
    record Seen(boolean screen, boolean packet) { }
    static Seen tick(Minecraft client, BlockPos provider, String dimension) {
        boolean shown = client.screen != null && client.player.containerMenu instanceof MonitorMenu;
        boolean packet = MonitorHighlightClient.liveEdges().stream().anyMatch(edge ->
                dimension.equals(edge.dimensionId()) && edge.positions().contains(provider));
        return new Seen(shown, packet);
    }
    private DebugDriverOptionalMonitorClient() { }
}
