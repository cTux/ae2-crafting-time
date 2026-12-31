package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChannelBranchTest {
    @Test
    void channelSelectionRequiresOneStarvedProviderAfterTheWholeBranchBoots() {
        assertEquals(-1, ChannelBranch.starvedIndex(8, 1));
        assertEquals(-1, ChannelBranch.starvedIndex(9, 0));
        assertEquals(-1, ChannelBranch.starvedIndex(9, 3));
        assertEquals(0, ChannelBranch.starvedIndex(9, 1));
        assertEquals(8, ChannelBranch.starvedIndex(9, 256));
    }
}
