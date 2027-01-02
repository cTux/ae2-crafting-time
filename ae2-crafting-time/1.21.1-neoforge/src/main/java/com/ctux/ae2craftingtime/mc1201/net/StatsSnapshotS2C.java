package com.ctux.ae2craftingtime.mc1201.net;

import com.ctux.ae2craftingtime.core.CraftingBlockReason;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.RowStatsRequestId;
import com.ctux.ae2craftingtime.core.StatsEntry;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.mc1201.ClientStats;
import com.ctux.ae2craftingtime.mc1201.ProviderHighlightClient;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record StatsSnapshotS2C(
        List<String> requestedKeys,
        List<StatsEntry> entries,
        Map<String, Long> networkAmounts,
        Map<String, Long> waitingTicks,
        Map<String, CraftingBlockReason> blockReasons,
        Map<String, Integer> chanceOutputs,
        Optional<TtcEstimate> totalTtcEstimate,
        long cpuContext,
        RowStatsRequestId requestId)
        implements CustomPacketPayload {
    public StatsSnapshotS2C(List<StatsEntry> entries, RowStatsRequestId requestId) {
        this(
                entries.stream().map(entry -> entry.key().outputId()).toList(),
                entries,
                Map.of(),
                Map.of(),
                Map.of(),
                Map.of(),
                Optional.empty(),
                requestId.cpuContext(),
                requestId);
    }

    public static final Type<StatsSnapshotS2C> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("ae2craftingtime", "stats_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StatsSnapshotS2C> STREAM_CODEC =
            StreamCodec.ofMember(StatsSnapshotS2C::encode, StatsSnapshotS2C::decode);

    @Override
    public Type<StatsSnapshotS2C> type() {
        return TYPE;
    }

    public static void encode(StatsSnapshotS2C packet, FriendlyByteBuf buffer) {
        StatsPacketCodec.writeSnapshot(
                buffer,
                new StatsPacketCodec.Snapshot(
                        packet.requestedKeys,
                        packet.entries,
                        packet.networkAmounts,
                        packet.waitingTicks,
                        packet.blockReasons,
                        packet.chanceOutputs,
                        packet.totalTtcEstimate,
                        packet.cpuContext,
                        packet.requestId));
    }

    public static StatsSnapshotS2C decode(FriendlyByteBuf buffer) {
        var snapshot = StatsPacketCodec.readSnapshot(buffer);
        return new StatsSnapshotS2C(
                snapshot.requestedKeys(),
                snapshot.entries(),
                snapshot.networkAmounts(),
                snapshot.waitingTicks(),
                snapshot.blockReasons(),
                snapshot.chanceOutputs(),
                snapshot.totalTtcEstimate(),
                snapshot.cpuContext(),
                snapshot.requestId());
    }

    public static void handle(StatsSnapshotS2C packet, IPayloadContext context) {
        context.enqueueWork(
                com.ctux.ae2craftingtime.mc1201.ClientConnectionSession.guard(
                        context.connection(),
                        () -> {
                            if (!com.ctux.ae2craftingtime.mc1201.ClientStatsRequests.acceptSnapshot(
                                    packet.requestId, packet.cpuContext)) return;
                            com.ctux.ae2craftingtime.core.DebugHub.emit(
                                    com.ctux.ae2craftingtime.core.DebugEvent.Side.CLIENT,
                                    () ->
                                            com.ctux.ae2craftingtime.core.DebugEvent.of(
                                                    com.ctux.ae2craftingtime.core.DebugEvent.Side
                                                            .CLIENT,
                                                    com.ctux.ae2craftingtime.core.DebugEvent.Module
                                                            .TIME,
                                                    com.ctux.ae2craftingtime.core.DebugEvent.Kind
                                                            .REPLY_RECEIVED,
                                                    com.ctux.ae2craftingtime.core.DebugHub
                                                            .consumeContext(
                                                                    context.connection(),
                                                                    packet.requestId.session(),
                                                                    packet.requestId.sequence()),
                                                    "ae2craftingtime:rows",
                                                    com.ctux.ae2craftingtime.core.DebugEvent.Outcome
                                                            .ACCEPTED));
                            ClientStats.CACHE.replace(
                                    packet.requestedKeys.stream().map(ProfileKey::new).toList(),
                                    packet.entries);
                            ProviderHighlightClient.prunePlates(packet.requestedKeys);
                            ClientStats.replaceNetworkAmounts(
                                    packet.requestedKeys, packet.networkAmounts);
                            ClientStats.replaceWaitingTicks(
                                    packet.requestedKeys, packet.waitingTicks);
                            ClientStats.replaceBlockReasons(
                                    packet.requestedKeys, packet.blockReasons, packet.cpuContext);
                            ClientStats.replaceChanceOutputs(
                                    packet.requestedKeys, packet.chanceOutputs, packet.cpuContext);
                            ClientStats.replaceTotalTtcEstimate(
                                    packet.totalTtcEstimate, packet.cpuContext);
                        }));
    }
}
