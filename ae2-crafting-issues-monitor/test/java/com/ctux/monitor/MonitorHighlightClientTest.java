package com.ctux.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class MonitorHighlightClientTest {
    @Test void trimmingOnlyAffectsTheCurrentDimensionAndDisconnectClearsAllBeams() {
        var first = new BlockPos(3, 70, -1);
        var second = new BlockPos(4, 71, -2);
        try {
            MonitorHighlightClient.accept(new MonitorHighlightPacket("grid", "overworld", "mod:item",
                    List.of(first, second)));
            MonitorHighlightClient.accept(new MonitorHighlightPacket("grid", "nether", "mod:item", List.of(first)));
            MonitorHighlightClient.trim("overworld", second::equals);
            var nether = new MonitorHighlightClient.Beam("nether", first);
            assertEquals(List.of(new MonitorHighlightClient.Beam("overworld", second), nether),
                    MonitorHighlightClient.renderBeams());
            MonitorHighlightClient.trim("overworld", pos -> false);
            assertEquals(1, MonitorHighlightClient.liveEdges().size());
            assertEquals(List.of(nether), MonitorHighlightClient.renderBeams());
        } finally {
            MonitorHighlightClient.clear();
        }
        assertEquals(List.of(), MonitorHighlightClient.renderBeams());
    }

    @Test void beamReachesBuildHeightOrRenderDistanceWithoutOverflow() {
        assertEquals(320, MonitorBeamHeight.top(-64, 320, 12));
        assertEquals(513, MonitorBeamHeight.top(320, 320, 12));
        assertEquals(337, MonitorBeamHeight.top(320, 320, 0));
        assertEquals(Integer.MAX_VALUE, MonitorBeamHeight.top(320, 320, Integer.MAX_VALUE));
    }
}
