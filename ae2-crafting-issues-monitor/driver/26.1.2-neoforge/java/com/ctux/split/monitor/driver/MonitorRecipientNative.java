package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorHighlightNetwork;
import com.ctux.monitor.MonitorHighlightPacket;
import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import com.mojang.authlib.GameProfile;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** The fixture inherits Alpha's actual negotiated play payload setup. */
final class MonitorRecipientNative {
    private static final Identifier HIGHLIGHT = Identifier.fromNamespaceAndPath(
            "ae2issuesmonitor", "highlight_v1");

    static EmbeddedChannel channel(Connection connection) {
        return new EmbeddedChannel(new ChannelInitializer<Channel>() {
            @Override protected void initChannel(Channel channel) {
                Connection.configureInMemoryPipeline(channel.pipeline(), PacketFlow.SERVERBOUND);
                connection.configurePacketHandler(channel.pipeline());
            }
        });
    }

    static Channel channelOf(Connection connection) { return connection.channel(); }

    static void verifyPlay(Connection connection) {
        if (connection.channel().pipeline().get("encoder") == null)
            throw new IllegalStateException("NeoForge fixture has no PLAY packet encoder");
    }

    static void negotiate(ServerPlayer requester, Connection fixture) {
        var real = connection(requester);
        if (!NetworkRegistry.hasChannel(real, null, HIGHLIGHT))
            throw new IllegalStateException("Genuine NeoForge Monitor play payload was not negotiated");
        var setup = ChannelAttributes.getPayloadSetup(real);
        var type = ChannelAttributes.getConnectionType(real);
        if (setup == null || type == null)
            throw new IllegalStateException("Genuine NeoForge connection has no negotiated state");
        ChannelAttributes.setPayloadSetup(fixture, setup);
        ChannelAttributes.setConnectionType(fixture, type);
        fixture.channel().attr(ChannelAttributes.ADHOC_CHANNELS).set(
                real.channel().attr(ChannelAttributes.ADHOC_CHANNELS).get());
        fixture.channel().attr(ChannelAttributes.COMMON_CHANNELS).set(
                real.channel().attr(ChannelAttributes.COMMON_CHANNELS).get());
        if (!NetworkRegistry.hasChannel(fixture, null, HIGHLIGHT))
            throw new IllegalStateException("NeoForge fixture lost negotiated payload setup");
    }

    static ServerPlayer create(MinecraftServer server, ServerLevel level, GameProfile profile,
            Connection connection, ServerPlayer requester) {
        var player = new FixturePlayer(server, level, profile);
        var cookie = new CommonListenerCookie(profile, 0, ClientInformation.createDefault(), false,
                requester.connection.getConnectionType());
        player.connection = new ServerGamePacketListenerImpl(server, connection, player, cookie);
        connection.setupOutboundProtocol(GameProtocols.CLIENTBOUND_TEMPLATE.bind(
                RegistryFriendlyByteBuf.decorator(server.registryAccess(), cookie.connectionType())));
        if (!NetworkRegistry.hasChannel(player.connection, HIGHLIGHT))
            throw new IllegalStateException("NeoForge fixture listener cannot send Monitor payload");
        return player;
    }

    /** ConfigSync skips synthetic ServerPlayer subclasses without a configuration login. */
    private static final class FixturePlayer extends ServerPlayer {
        private FixturePlayer(MinecraftServer server, ServerLevel level, GameProfile profile) {
            super(server, level, profile, ClientInformation.createDefault());
        }
    }

    static Connection connection(ServerPlayer player) { return player.connection.getConnection(); }

    static MonitorHighlightPacket decode(Object message) {
        if (!(message instanceof ClientboundCustomPayloadPacket packet) ||
                !(packet.payload() instanceof MonitorHighlightNetwork.Payload payload)) return null;
        return payload.value();
    }

    static boolean sendProbe(ServerPlayer recipient, CoreMonitorDiagnostics.Target target) {
        return MonitorHighlightNetwork.send(recipient, target);
    }
}
