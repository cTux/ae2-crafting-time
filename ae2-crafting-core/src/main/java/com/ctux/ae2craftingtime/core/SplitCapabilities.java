package com.ctux.ae2craftingtime.core;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Runtime capability markers are set after a split module finishes required registration. */
public final class SplitCapabilities {
    private static final Set<String> FUNCTIONAL = ConcurrentHashMap.newKeySet();

    private SplitCapabilities() { }

    public static void functional(String id) {
        if (!id.matches("ae2crafting(?:time|core|guide|debug)|ae2issuesmonitor"))
            throw new IllegalArgumentException("Unknown split capability " + id);
        FUNCTIONAL.add(id);
    }

    public static boolean has(String id) {
        return FUNCTIONAL.contains(id);
    }
}
