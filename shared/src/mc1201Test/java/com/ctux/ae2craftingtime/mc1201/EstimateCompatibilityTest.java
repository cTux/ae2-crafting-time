package com.ctux.ae2craftingtime.mc1201;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ctux.ae2craftingtime.core.CraftingJobEstimate;
import com.ctux.ae2craftingtime.core.CraftingJobEstimateCodec;
import com.ctux.ae2craftingtime.core.CraftingJobRecovery;
import com.ctux.ae2craftingtime.core.ProfileAmounts;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.mc1201.net.TtcEstimatePacketCodec;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class EstimateCompatibilityTest {
    private static final UUID JOB = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");
    private static final ProfileKey WATER = new ProfileKey("grid:é", "minecraft:water");

    // A complete v1 graph with one root, 1250 mB remaining and no dependencies.
    private static byte[] savedJob() {
        return HexFormat.of()
                .parseHex(
                        "01"
                                + "00112233445566778899aabbccddeeff"
                                + "00000007"
                                + "677269643ac3a9"
                                + "01"
                                + "00000001"
                                + "00000000"
                                + "0000000f"
                                + "6d696e6563726166743a7761746572"
                                + "00000000000004e2"
                                + "00000000");
    }

    private static CompoundTag cpu(byte[] bytes) {
        var job = new CompoundTag();
        job.putLong("remainingAmount", 101250);
        job.putByteArray("ae2craftingtime:estimate", bytes);
        var cpu = new CompoundTag();
        cpu.put("job", job);
        return cpu;
    }

    @Test
    void restoresVersionOneAndSendsOnlyTheComputedDurationAndConfidence() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        var data = cpu(savedJob());
        recovery.read(SavedEstimateTag.read(data), null);
        lifecycle.ready(server);
        var live =
                recovery.attach(server, JOB, WATER.outputId(), WATER.networkId(), true)
                        .orElseThrow();
        assertFalse(recovery.hasPending());
        long normalized = ProfileAmounts.normalize(WATER.outputId(), 81000, 101250);
        assertEquals(1250, normalized);
        assertEquals(Map.of(WATER, normalized), live.snapshot().orElseThrow().remainingAmounts());
        assertArrayEquals(savedJob(), CraftingJobEstimateCodec.encode(JOB, live).orElseThrow());

        var estimate =
                live.remainingEstimate(
                        (key, amount) -> Optional.of(new TtcEstimate(amount / 1000.0, true)));
        var packet = new FriendlyByteBuf(Unpooled.buffer());
        try {
            TtcEstimatePacketCodec.write(packet, estimate);
            var bytes = new byte[packet.readableBytes()];
            packet.readBytes(bytes);
            assertArrayEquals(HexFormat.of().parseHex("013ff400000000000001"), bytes);
            for (int length = 0; length < bytes.length; length++) {
                var prefix = new FriendlyByteBuf(packet.slice(0, length));
                assertThrows(
                        IndexOutOfBoundsException.class, () -> TtcEstimatePacketCodec.read(prefix));
            }
        } finally {
            packet.release();
        }
    }

    @Test
    void rejectedSaveCannotRevivePendingProgressOrRewriteTheNativeJob() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        lifecycle.ready(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        for (var bytes :
                new byte[][] {
                    Arrays.copyOf(savedJob(), savedJob().length - 1),
                    new byte[CraftingJobEstimateCodec.MAX_BYTES + 1]
                }) {
            recovery.read(savedJob(), null);
            assertTrue(recovery.hasPending());
            var data = cpu(bytes);
            var original = data.copy();
            recovery.read(SavedEstimateTag.read(data), null);
            assertFalse(recovery.hasPending());
            assertTrue(
                    recovery.attach(server, JOB, WATER.outputId(), WATER.networkId(), true)
                            .isEmpty());
            assertEquals(original, data);
        }
        recovery.read(savedJob(), null);
        assertTrue(recovery.attach(server, JOB, WATER.outputId(), "other-grid", true).isEmpty());
        assertTrue(
                recovery.attach(server, JOB, WATER.outputId(), WATER.networkId(), true).isEmpty());
    }

    @Test
    void networkLimitCountsUtf8BytesAndOutputLimitAcceptsExactly128AsciiBytes() {
        var network = "é".repeat(2048);
        var output = "a:" + "b".repeat(126);
        var root = new ProfileKey(network, output);
        var graph = new CraftingJobEstimate(root, Map.of(root, Long.MAX_VALUE), Map.of());
        var bytes = CraftingJobEstimateCodec.encode(JOB, graph).orElseThrow();
        assertEquals(
                graph.snapshot().orElseThrow(),
                CraftingJobEstimateCodec.decode(bytes).orElseThrow().graph());
        var oversized = new ProfileKey(network + "x", output);
        assertTrue(
                CraftingJobEstimateCodec.encode(
                                JOB,
                                new CraftingJobEstimate(oversized, Map.of(oversized, 1L), Map.of()))
                        .isEmpty());
    }
}
