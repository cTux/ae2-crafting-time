package com.ctux.monitor;

import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

@SuppressWarnings({"deprecation", "removal"})
public final class MonitorHighlightNetwork {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("ae2issuesmonitor", "highlight"), () -> "1",
            NetworkRegistry.acceptMissingOr("1"::equals), NetworkRegistry.acceptMissingOr("1"::equals));

    private MonitorHighlightNetwork() { }

    static void register() {
        CHANNEL.registerMessage(0, MonitorHighlightPacket.class, MonitorHighlightPacket::write,
                MonitorHighlightPacket::read, (packet, context) -> {
                    var ctx = context.get();
                    ctx.enqueueWork(() -> MonitorHighlightClient.accept(packet));
                    ctx.setPacketHandled(true);
                }, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
    }

    public static boolean send(ServerPlayer player, CoreMonitorDiagnostics.Target target) {
        if (!CHANNEL.isRemotePresent(player.connection.connection)) return false;
        var packet = new MonitorHighlightPacket(target.networkId(), target.dimension(),
                target.output(), target.positions());
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        MonitorHighlightBoundary.record(player, packet);
        return true;
    }
}
