package com.ctux.monitor;

import com.ctux.ae2craftingtime.core.PacketLimits;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MonitorHighlightPacketTest {
    @Test void maximumScopeAndOrderedPositionsRoundTrip() {
        var positions = new ArrayList<BlockPos>();
        for (int i = 0; i < PacketLimits.MAX_HIGHLIGHT_POSITIONS; i++)
            positions.add(new BlockPos(-i, -64 + i, 1024 + i));
        var packet = new MonitorHighlightPacket("g".repeat(128), "d".repeat(128),
                "mod:" + "x".repeat(124), positions);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            MonitorHighlightPacket.write(packet, buffer);
            assertEquals(packet, MonitorHighlightPacket.read(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test void rejectsBadCountsBeforeReadingAnyPosition() {
        for (int count : new int[] {-1, 0, PacketLimits.MAX_HIGHLIGHT_POSITIONS + 1}) {
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buffer.writeUtf("grid");
                buffer.writeUtf("minecraft:overworld");
                buffer.writeUtf("minecraft:diamond");
                buffer.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> MonitorHighlightPacket.read(buffer));
            } finally {
                buffer.release();
            }
        }
    }

    @Test void rejectsInvalidScopeAndResourceIdentifiers() {
        var positions = List.of(BlockPos.ZERO);
        for (String invalid : new String[] {null, "x".repeat(129)}) {
            assertThrows(IllegalArgumentException.class,
                    () -> new MonitorHighlightPacket(invalid, "dim", "mod:item", positions));
            assertThrows(IllegalArgumentException.class,
                    () -> new MonitorHighlightPacket("grid", invalid, "mod:item", positions));
        }
        assertThrows(IllegalArgumentException.class,
                () -> new MonitorHighlightPacket("grid", "dim", "mod:item", null));
        assertThrows(IllegalArgumentException.class,
                () -> new MonitorHighlightPacket("grid", "dim", "bad id", positions));
    }

    @Test void copiesThePrivateTargetAndRejectsUnboundedPositions() {
        var source = new ArrayList<BlockPos>();
        source.add(new BlockPos(2, 72, 5));
        var packet = new MonitorHighlightPacket("grid", "minecraft:overworld",
                "minecraft:diamond", source);
        source.clear();
        assertEquals(1, packet.positions().size());
        assertThrows(UnsupportedOperationException.class,
                () -> packet.positions().add(BlockPos.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new MonitorHighlightPacket("grid", "minecraft:overworld",
                        "minecraft:diamond", Collections.nCopies(
                                PacketLimits.MAX_HIGHLIGHT_POSITIONS + 1, BlockPos.ZERO)));
        assertThrows(IllegalArgumentException.class,
                () -> new MonitorHighlightPacket("grid", "minecraft:overworld",
                        "minecraft:diamond", java.util.List.of()));
    }
}
