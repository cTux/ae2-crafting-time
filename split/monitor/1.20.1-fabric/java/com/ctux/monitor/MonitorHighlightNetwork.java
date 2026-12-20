package com.ctux.monitor;

import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class MonitorHighlightNetwork {
    static final ResourceLocation ID = new ResourceLocation("ae2issuesmonitor", "highlight_v1");
    private MonitorHighlightNetwork() { }

    public static boolean send(ServerPlayer player, CoreMonitorDiagnostics.Target target) {
        if (!ServerPlayNetworking.canSend(player, ID)) return false;
        var packet = new MonitorHighlightPacket(target.networkId(), target.dimension(),
                target.output(), target.positions());
        var buffer = PacketByteBufs.create();
        MonitorHighlightPacket.write(packet, buffer);
        ServerPlayNetworking.send(player, ID, buffer);
        MonitorHighlightBoundary.record(player, packet);
        return true;
    }
}
