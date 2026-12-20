package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorHighlightNetwork;
import com.ctux.monitor.MonitorHighlightPacket;
import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.impl.networking.ChannelInfoHolder;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** Fabric's real client's advertised channels seed the new play listener. */
final class MonitorRecipientNative {
    private static final ResourceLocation HIGHLIGHT = new ResourceLocation("ae2issuesmonitor", "highlight_v1");

    static EmbeddedChannel channel(Connection connection) {
        var channel = new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);
        channel.runPendingTasks();
        return channel;
    }

    static void verifyPlay(Connection connection) {
        if (connection.channel().attr(Connection.ATTRIBUTE_PROTOCOL).get() != ConnectionProtocol.PLAY)
            throw new IllegalStateException("Fabric fixture did not enter PLAY protocol");
    }

    static void negotiate(ServerPlayer requester, Connection fixture) {
        var channels = ServerPlayNetworking.getSendable(requester);
        if (!channels.contains(HIGHLIGHT))
            throw new IllegalStateException("Genuine Fabric Monitor channel was not advertised");
        ((ChannelInfoHolder) fixture).getPendingChannelsNames().addAll(channels);
    }

    static ServerPlayer create(MinecraftServer server, ServerLevel level, GameProfile profile,
            Connection connection, ServerPlayer requester) {
        var player = new ServerPlayer(server, level, profile);
        player.connection = new ServerGamePacketListenerImpl(server, connection, player);
        if (!ServerPlayNetworking.canSend(player, HIGHLIGHT))
            throw new IllegalStateException("Fabric fixture did not inherit real client channels");
        return player;
    }

    static Connection connection(ServerPlayer player) { return player.connection.connection; }

    static MonitorHighlightPacket decode(Object message) {
        if (!(message instanceof ClientboundCustomPayloadPacket packet) ||
                !HIGHLIGHT.equals(packet.getIdentifier())) return null;
        var copy = packet.getData().copy();
        try { return MonitorHighlightPacket.read(new FriendlyByteBuf(copy)); }
        finally { copy.release(); }
    }

    static boolean sendProbe(ServerPlayer recipient, CoreMonitorDiagnostics.Target target) {
        return MonitorHighlightNetwork.send(recipient, target);
    }
}
