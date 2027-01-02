package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ProviderDispatchRecoveryTest {
    @Test
    void blockingRecoveryAcceptsAFullBatchAndLeavesOneInputQueuedOnRefill() {
        int free = 0;
        for (int slot = 0; slot < 27; slot++) {
            free += 64 - ProviderDispatchStatusScenario.recoverySlotCount(slot, 27);
        }
        assertEquals(3, free);
    }
}
