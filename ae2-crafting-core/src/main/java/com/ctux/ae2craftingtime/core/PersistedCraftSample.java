package com.ctux.ae2craftingtime.core;

public record PersistedCraftSample(long amount, long durationTicks) {
    public static boolean valid(long amount, long durationTicks) {
        return amount > 0 && durationTicks > 0;
    }
}
