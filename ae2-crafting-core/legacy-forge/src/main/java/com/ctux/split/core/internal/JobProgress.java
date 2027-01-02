package com.ctux.split.core.internal;

/** A changed sample represents a transition. Repeated samples retain the same instance. */
record JobProgress(long amount, long since, boolean delayed) {
    static JobProgress sample(JobProgress previous, long amount, long tick) {
        if (previous == null || previous.amount != amount)
            return new JobProgress(amount, tick, false);
        if (!previous.delayed && tick - previous.since >= 600)
            return new JobProgress(amount, previous.since, true);
        return previous;
    }
}
