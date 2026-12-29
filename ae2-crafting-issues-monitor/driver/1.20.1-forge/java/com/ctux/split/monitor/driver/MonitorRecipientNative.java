package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorHighlightNetwork;
import com.ctux.monitor.MonitorHighlightPacket;
import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.network.NetworkHooks;

/** Forge's actual FML channel negotiation is copied from the connected requester. */
final class MonitorRecipientNative {
    private static final ResourceLocation HIGHLIGHT = java.util.Objects.requireNonNull(ResourceLocation.tryBuild("ae2issuesmonitor", "highlight"));

    static EmbeddedChannel channel(Connection connection) {
        var channel = new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);
        channel.runPendingTasks();
        return channel;
    }

    static io.netty.channel.Channel channelOf(Connection connection) { return connection.channel(); }

    static void verifyPlay(Connection connection) {
        if (connection.channel().attr(Connection.ATTRIBUTE_PROTOCOL).get() != ConnectionProtocol.PLAY)
            throw new IllegalStateException("Forge fixture did not enter PLAY protocol");
    }

    static void negotiate(ServerPlayer requester, Connection fixture) {
        var real = connection(requester);
        var data = NetworkHooks.getConnectionData(real);
        if (data == null || !data.getChannels().containsKey(HIGHLIGHT) ||
                !data.getModData().containsKey("ae2issuesmonitor"))
            throw new IllegalStateException("Genuine Forge Monitor channel was not negotiated");
        for (String key : new String[] {"fml:conndata", "minecraft:netregistry"}) {
            var attribute = AttributeKey.<Object>valueOf(key);
            fixture.channel().attr(attribute).set(real.channel().attr(attribute).get());
        }
        if (NetworkHooks.getConnectionData(fixture) != data)
            throw new IllegalStateException("Forge fixture did not inherit genuine channel negotiation");
    }

    static ServerPlayer create(MinecraftServer server, ServerLevel level, GameProfile profile,
            Connection connection, ServerPlayer requester) {
        var player = new ServerPlayer(server, level, profile);
        player.connection = new ServerGamePacketListenerImpl(server, connection, player);
        return player;
    }

    static Connection connection(ServerPlayer player) { return player.connection.connection; }

    static MonitorHighlightPacket decode(Object message) {
        if (!(message instanceof ClientboundCustomPayloadPacket packet) ||
                !HIGHLIGHT.equals(packet.getIdentifier())) return null;
        var copy = packet.getData().copy();
        try {
            var buffer = new FriendlyByteBuf(copy);
            if (buffer.readUnsignedByte() != 0)
                throw new IllegalStateException("Unexpected Forge Monitor message discriminator");
            return MonitorHighlightPacket.read(buffer);
        } finally { copy.release(); }
    }

    static boolean sendProbe(ServerPlayer recipient, CoreMonitorDiagnostics.Target target) {
        return MonitorHighlightNetwork.send(recipient, target);
    }
}
