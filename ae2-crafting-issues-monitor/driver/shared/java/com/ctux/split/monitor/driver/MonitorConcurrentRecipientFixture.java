package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorHighlightPacket;
import com.ctux.split.core.internal.CoreMonitorDiagnostics;
import com.mojang.authlib.GameProfile;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Driver-only second recipient using Alpha's negotiated play channel and a real packet observer. */
final class MonitorConcurrentRecipientFixture {
    private static final String HANDLER = "ae2issuesmonitor_driver_outbound";
    private static final UUID FIXTURE_ID = UUID.fromString("fb410ed6-b38c-4d06-b76d-47ec97aaaadd");
    private static final List<MonitorHighlightPacket> REAL = new CopyOnWriteArrayList<>();
    private static final List<MonitorHighlightPacket> FIXTURE = new CopyOnWriteArrayList<>();
    private static ServerPlayer second;
    private static Channel realChannel;
    private static EmbeddedChannel fixtureChannel;
    private static ServerLevel level;
    private static MinecraftServer server;
    private static UUID requesterId;
    private static CoreMonitorDiagnostics.Target expected;

    static boolean isFixture(ServerPlayer player) { return player == second; }
    static boolean active() { return fixtureChannel != null; }
    static int realPackets() { return REAL.size(); }
    static int fixturePackets() { return FIXTURE.size(); }

    static void start(MinecraftServer host, ServerPlayer requester, CoreMonitorDiagnostics.Target target)
            throws Exception {
        if (second != null || host.getPlayerList().getPlayer(FIXTURE_ID) != null)
            throw new IllegalStateException("Second Monitor fixture identity is already occupied");
        if (target == null || target.positions().isEmpty())
            throw new IllegalStateException("Privacy probe has no authorized target");
        server = host;
        requesterId = requester.getUUID();
        expected = target;
        level = (ServerLevel) requester.level();
        var profile = new GameProfile(FIXTURE_ID, "Ae2ctBetaFixture");
        var connection = new Connection(PacketFlow.SERVERBOUND);
        fixtureChannel = MonitorRecipientNative.channel(connection);
        if (MonitorRecipientNative.channelOf(connection) != fixtureChannel || !fixtureChannel.isOpen())
            throw new IllegalStateException("Controlled play connection did not attach to its channel");
        MonitorRecipientNative.negotiate(requester, connection);
        second = MonitorRecipientNative.create(host, level, profile, connection, requester);
        second.setPos(requester.getX() + 3, requester.getY(), requester.getZ());
        drainFixture();
        MonitorRecipientNative.verifyPlay(connection);
        realChannel = MonitorRecipientNative.channelOf(MonitorRecipientNative.connection(requester));
        REAL.clear();
        FIXTURE.clear();
        onRealChannel(() -> realChannel.pipeline().addLast(HANDLER, new Outbound(REAL)));
        fixtureChannel.pipeline().addLast(HANDLER, new Outbound(FIXTURE));

        // This is the production sender, with the exact authorized payload Alpha will later request.
        if (!MonitorRecipientNative.sendProbe(second, target))
            throw new IllegalStateException("Controlled player failed production Monitor channel gate");
        settle();
        if (FIXTURE.size() != 1 || !matches(FIXTURE.get(0)) || !REAL.isEmpty())
            throw new IllegalStateException("Controlled play channel did not deliver the expected Monitor payload");
        FIXTURE.clear();

        var playerList = host.getPlayerList();
        Field playersField = field(playerList, List.class);
        @SuppressWarnings("unchecked") var players = (List<ServerPlayer>) playersField.get(playerList);
        Field mapField = field(playerList, Map.class);
        @SuppressWarnings("unchecked") var byId = (Map<UUID, ServerPlayer>) mapField.get(playerList);
        players.add(second);
        byId.put(FIXTURE_ID, second);
        level.addNewPlayer(second);
        if (playerList.getPlayer(FIXTURE_ID) != second || !playerList.getPlayers().contains(second) ||
                !level.players().contains(second))
            throw new IllegalStateException("Second Monitor recipient was not registered in list and level");
        settle();
    }

    static void assertDeniedQuiet() throws Exception {
        settle();
        if (!REAL.isEmpty() || !FIXTURE.isEmpty())
            throw new IllegalStateException("Denied Monitor request emitted a payload to a recipient");
    }

    static void finish(Path output) throws Exception {
        if (second == null) throw new IllegalStateException("Second Monitor fixture was never registered");
        settle();
        var receipt = new com.google.gson.JsonObject();
        receipt.addProperty("requesterUuid", requesterId.toString());
        receipt.addProperty("fixtureUuid", FIXTURE_ID.toString());
        receipt.addProperty("realRecipient", REAL.size());
        receipt.addProperty("fixtureRecipient", FIXTURE.size());
        receipt.addProperty("productionProbeVerified", true);
        receipt.addProperty("negotiatedPlayChannel", true);
        receipt.addProperty("concurrentServerPlayers", server.getPlayerList().getPlayers().size());
        var observed = REAL.isEmpty() ? null : REAL.get(0);
        receipt.addProperty("payloadNetwork", observed == null ? "" : observed.networkId());
        receipt.addProperty("payloadDimension", observed == null ? "" : observed.dimensionId());
        receipt.addProperty("payloadOutput", observed == null ? "" : observed.outputId());
        var positions = new com.google.gson.JsonArray();
        if (observed != null) for (var pos : observed.positions())
            positions.add(pos.getX() + "," + pos.getY() + "," + pos.getZ());
        receipt.add("payloadPositions", positions);
        boolean pass = receipt.get("concurrentServerPlayers").getAsInt() == 2 &&
                REAL.size() == 1 && FIXTURE.isEmpty() && matches(observed);
        receipt.addProperty("pass", pass);
        Files.createDirectories(output);
        Files.writeString(output.resolve("monitor-privacy-boundary.json"), receipt.toString());
        cleanup();
        if (!pass) throw new IllegalStateException("Monitor outbound boundary was not private or target changed");
    }

    static void cleanup() {
        try {
            if (second != null && server != null) {
                var playerList = server.getPlayerList();
                ((List<?>) field(playerList, List.class).get(playerList)).remove(second);
                ((Map<?, ?>) field(playerList, Map.class).get(playerList)).remove(FIXTURE_ID);
                if (level.players().contains(second))
                    level.removePlayerImmediately(second, Entity.RemovalReason.DISCARDED);
            }
            if (realChannel != null) onRealChannel(() -> {
                if (realChannel.pipeline().get(HANDLER) != null) realChannel.pipeline().remove(HANDLER);
            });
        } catch (Exception error) {
            throw new IllegalStateException("Could not remove controlled Monitor recipient", error);
        } finally {
            if (fixtureChannel != null) fixtureChannel.finishAndReleaseAll();
            second = null;
            realChannel = null;
            fixtureChannel = null;
            requesterId = null;
            expected = null;
            REAL.clear();
            FIXTURE.clear();
        }
    }

    private static boolean matches(MonitorHighlightPacket packet) {
        return packet != null && expected != null &&
                expected.networkId().equals(packet.networkId()) &&
                expected.dimension().equals(packet.dimensionId()) &&
                expected.output().equals(packet.outputId()) &&
                expected.positions().equals(packet.positions());
    }

    private static void settle() throws Exception {
        if (fixtureChannel != null) drainFixture();
        if (realChannel != null) onRealChannel(() -> { });
        if (fixtureChannel != null) drainFixture();
    }

    private static void drainFixture() {
        fixtureChannel.runPendingTasks();
        fixtureChannel.runScheduledPendingTasks();
        fixtureChannel.flushOutbound();
        fixtureChannel.runPendingTasks();
        fixtureChannel.checkException();
    }

    private static void onRealChannel(Runnable operation) throws Exception {
        if (realChannel.eventLoop().inEventLoop()) operation.run();
        else realChannel.eventLoop().submit(operation).get(5, TimeUnit.SECONDS);
    }

    private static Field field(net.minecraft.server.players.PlayerList list, Class<?> kind)
            throws NoSuchFieldException, IllegalAccessException {
        var matches = new java.util.ArrayList<Field>();
        for (Class<?> current = list.getClass(); current != null; current = current.getSuperclass())
            for (var field : current.getDeclaredFields()) {
                String signature = field.getGenericType().getTypeName();
                if (!kind.isAssignableFrom(field.getType()) ||
                        !signature.contains(ServerPlayer.class.getName()) ||
                        (kind == Map.class && !signature.contains(UUID.class.getName()))) continue;
                field.setAccessible(true);
                matches.add(field);
            }
        if (kind == List.class && matches.size() > 1)
            matches.removeIf(candidate -> {
                try { return candidate.get(list) == list.getPlayers(); }
                catch (IllegalAccessException error) { throw new IllegalStateException(error); }
            });
        if (matches.size() != 1)
            throw new NoSuchFieldException("Expected one PlayerList " + kind.getSimpleName() +
                    "<ServerPlayer>, found " + matches.size());
        return matches.get(0);
    }

    private static final class Outbound extends ChannelDuplexHandler {
        private final List<MonitorHighlightPacket> packets;
        private Outbound(List<MonitorHighlightPacket> packets) { this.packets = packets; }
        @Override public void write(ChannelHandlerContext context, Object message, ChannelPromise promise)
                throws Exception {
            var packet = MonitorRecipientNative.decode(message);
            if (packet != null) packets.add(packet);
            super.write(context, message, promise);
        }
    }
}
