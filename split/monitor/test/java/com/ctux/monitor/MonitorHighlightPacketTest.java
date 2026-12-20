package com.ctux.monitor;

import com.ctux.ae2craftingtime.core.PacketLimits;
import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MonitorHighlightPacketTest {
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
