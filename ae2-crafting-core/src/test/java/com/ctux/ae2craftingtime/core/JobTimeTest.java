package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class JobTimeTest {
    @Test
    void completedJobsUseNetworkHistoryAndSubtractElapsedTime() {
        var profiler = new CraftProfiler(2);
        var key = new ProfileKey("grid", "minecraft:glass");
        profiler.recordJob(key, ProfileUnit.ITEM, 0, 1);
        profiler.recordJob(key, ProfileUnit.ITEM, 1, 0);
        profiler.setEnabled(false);
        profiler.recordJob(key, ProfileUnit.ITEM, 1, 1);
        assertEquals(-1, profiler.remainingSeconds(key, 1, 0));
        profiler.setEnabled(true);
        profiler.recordJob(key, ProfileUnit.ITEM, 4, 2_000_000_000L);
        var restored = new CraftProfiler(2);
        restored.loadSamples(profiler.snapshotSamples());
        assertEquals(4, restored.remainingSeconds(key, 8, 0));
        assertEquals(3, restored.remainingSeconds(key, 8, 1_500_000_000L));
        assertEquals(0, restored.remainingSeconds(key, 8, 5_000_000_000L));
        assertEquals(-1, restored.remainingSeconds(new ProfileKey("other", key.outputId()), 8, 0));
    }
}
