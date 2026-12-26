package com.ctux.split.debug.driver;

/** Exact native diagnostic graph; drivers stay installed when Debug itself is absent. */
record DebugGraphSpec(boolean time, boolean guide, boolean monitor,
        boolean serverDebugMod, boolean clientDebugMod,
        boolean serverLog, boolean clientLog) {
    static DebugGraphSpec forCase(String name) {
        return switch (name) {
            case "core" -> new DebugGraphSpec(false, false, false, false, false, false, false);
            case "debug" -> new DebugGraphSpec(false, false, false, true, true, true, true);
            case "full", "rotate" -> new DebugGraphSpec(true, true, true, true, true, true, true);
            case "removed" -> new DebugGraphSpec(true, true, true, false, false, false, false);
            case "client" -> new DebugGraphSpec(true, true, true, false, true, false, true);
            case "server" -> new DebugGraphSpec(true, true, true, true, false, true, false);
            case "failed" -> new DebugGraphSpec(true, true, true, true, true, false, false);
            case "time" -> new DebugGraphSpec(true, false, false, false, false, false, false);
            case "time-guide" -> new DebugGraphSpec(true, true, false, false, false, false, false);
            case "time-monitor" -> new DebugGraphSpec(true, false, true, false, false, false, false);
            case "time-debug" -> new DebugGraphSpec(true, false, false, true, true, true, true);
            case "guide-debug" -> new DebugGraphSpec(false, true, false, true, true, true, true);
            case "monitor-debug" -> new DebugGraphSpec(false, false, true, true, true, true, true);
            default -> throw new IllegalArgumentException("Unreviewed Debug graph: " + name);
        };
    }

    boolean correlateTime() { return time && serverLog && clientLog; }
}
