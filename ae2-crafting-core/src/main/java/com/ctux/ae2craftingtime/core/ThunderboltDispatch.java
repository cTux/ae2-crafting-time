package com.ctux.ae2craftingtime.core;

import java.util.UUID;
import java.util.function.IntSupplier;

/** Only the native CPU currently executing this batch can own its outputs. */
public record ThunderboltDispatch(UUID job, Object cpu) {
    private static final ThreadLocal<ThunderboltDispatch> ACTIVE = new ThreadLocal<>();

    public int execute(IntSupplier operation) {
        var previous = ACTIVE.get();
        ACTIVE.set(this);
        try {
            return operation.getAsInt();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static Object owner(UUID job) {
        var active = ACTIVE.get();
        return active != null && job != null && job.equals(active.job) ? active.cpu : null;
    }
}
