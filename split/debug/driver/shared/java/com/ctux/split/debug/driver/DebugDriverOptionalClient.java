package com.ctux.split.debug.driver;

import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.mc1201.ClientStatsRequests;
import com.ctux.monitor.MonitorMenu;
import net.minecraft.client.Minecraft;

/** Loaded only when the full optional Time and Monitor graph is present. */
final class DebugDriverOptionalClient {
    record Seen(boolean time, boolean monitor, boolean packet) { }
    static Seen tick(Minecraft client, int connectedTicks,
            net.minecraft.core.BlockPos provider, String dimension) {
        boolean time = client.screen != null &&
                client.player.containerMenu instanceof appeng.menu.me.crafting.CraftingCPUMenu;
        boolean monitor = client.screen != null && client.player.containerMenu instanceof MonitorMenu;
        if (time && connectedTicks % 10 == 0)
            ClientStatsRequests.request(new ProfileKey("minecraft:smooth_stone"));
        boolean packet = com.ctux.monitor.MonitorHighlightClient.liveEdges().stream()
                .anyMatch(edge -> dimension.equals(edge.dimensionId()) &&
                        edge.positions().contains(provider));
        return new Seen(time, monitor, packet);
    }
    private DebugDriverOptionalClient() { }
}
