package com.ctux.monitor;

final class MonitorBeamHeight {
    static int top(int providerY, int upperBuildBoundary, int renderDistanceChunks) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max((long) upperBuildBoundary,
                (long) providerY + 1 + Math.max(1, renderDistanceChunks) * 16L));
    }
}
