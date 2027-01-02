package com.ctux.split.core.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JobProgressTest {
    @Test
    void aDelayOpensOnceAndProgressRestartsTheClock() {
        var initial = JobProgress.sample(null, 0, 100);
        assertFalse(initial.delayed());
        assertSame(initial, JobProgress.sample(initial, 0, 699));
        var delayed = JobProgress.sample(initial, 0, 700);
        assertTrue(delayed.delayed());
        assertSame(delayed, JobProgress.sample(delayed, 0, 900));
        var recovered = JobProgress.sample(delayed, 1, 901);
        assertFalse(recovered.delayed());
        assertEquals(901, recovered.since());
        assertSame(recovered, JobProgress.sample(recovered, 1, 1500));
        assertTrue(JobProgress.sample(recovered, 1, 1502).delayed());
    }
}
