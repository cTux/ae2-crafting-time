package com.ctux.monitor;

import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class MonitorHighlightNetwork {
    public record Payload(MonitorHighlightPacket value) implements CustomPacketPayload {
        static final Type<Payload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath("ae2issuesmonitor", "highlight_v1"));
        static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.ofMember(
                (packet, buffer) -> MonitorHighlightPacket.write(packet.value, buffer),
                buffer -> new Payload(MonitorHighlightPacket.read(buffer)));
        @Override public Type<Payload> type() { return TYPE; }
    }

    private MonitorHighlightNetwork() { }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Payload.TYPE, Payload.CODEC,
                (payload, context) -> context.enqueueWork(() -> MonitorHighlightClient.accept(payload.value())));
    }

    public static boolean send(ServerPlayer player, CoreMonitorDiagnostics.Target target) {
        if (!NetworkRegistry.hasChannel(player.connection, Payload.TYPE.id())) return false;
        var packet = new MonitorHighlightPacket(target.networkId(), target.dimension(),
                target.output(), target.positions());
        PacketDistributor.sendToPlayer(player, new Payload(packet));
        MonitorHighlightBoundary.record(player, packet);
        return true;
    }
}
