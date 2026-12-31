package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChannelBranchTest {
    @Test
    void recheckAllocationOnlyAfterRepathsThatShouldRestoreStarvation() {
        var phases =
                java.util.stream.IntStream.rangeClosed(0, 15)
                        .filter(ProviderDispatchStatusScenario::needsChannelAlignment)
                        .boxed()
                        .toList();
        assertEquals(java.util.List.of(7, 8, 13), phases);
    }

    @Test
    void channelSelectionRequiresOneStarvedProviderAfterTheWholeBranchBoots() {
        assertEquals(-1, ChannelBranch.starvedIndex(8, 1));
        assertEquals(-1, ChannelBranch.starvedIndex(9, 0));
        assertEquals(-1, ChannelBranch.starvedIndex(9, 3));
        assertEquals(0, ChannelBranch.starvedIndex(9, 1));
        assertEquals(8, ChannelBranch.starvedIndex(9, 256));
    }
}
