package com.ctux.ae2craftingtime.core;

import com.ctux.ae2craftingtime.core.CraftProfiler.DelayedEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tracks notification episodes separately from live stall detection. */
final class DelayTracker {
    private boolean delayedEnabled = true;
    private final Map<Object, Set<ProfileKey>> delayedNotified = new IdentityHashMap<>();
    private final Map<Object, Set<ProfileKey>> delayedResolved = new IdentityHashMap<>();

    boolean enabled() {
        return delayedEnabled;
    }

    void configure(boolean detect) {
        if (delayedEnabled && !detect) {
            // Resolve the visible warning without rearming chat for the same episode.
            delayedNotified.forEach((scope, keys) ->
                    delayedResolved.computeIfAbsent(scope, ignored -> new HashSet<>()).addAll(keys));
        }
        delayedEnabled = detect;
    }

    void clear() {
        delayedNotified.clear();
        delayedResolved.clear();
    }

    void clear(Object scope) {
        delayedNotified.remove(scope);
        delayedResolved.remove(scope);
    }

    void collectKeys(Object scope, Set<ProfileKey> keys) {
        keys.addAll(delayedNotified.getOrDefault(scope, Set.of()));
        keys.addAll(delayedResolved.getOrDefault(scope, Set.of()));
    }

    void forget(ProfileKey key) {
        delayedNotified.values().forEach(notified -> notified.remove(key));
        delayedNotified.values().removeIf(Set::isEmpty);
    }

    List<DelayedEvent> pollNewlyDelayed(Object scope, long tick,
            Map<ProfileKey, StallDiagnostic> currentlyDelayed, OutputStatusHistory statuses) {
        var notified = delayedNotified.computeIfAbsent(scope, ignored -> new HashSet<>());
        // Progress that clears the stall ends the episode and re-arms notification.
        // Drop remembered DELAYED for resolved keys so login resync and world
        // save never resurrect a recovered plate; a later transition re-adds it.
        var resolved = new HashSet<>(notified);
        resolved.removeAll(currentlyDelayed.keySet());
        if (!resolved.isEmpty()) {
            delayedResolved.computeIfAbsent(scope, ignored -> new HashSet<>()).addAll(resolved);
            for (var key : resolved) {
                statuses.forgetStatus(key);
            }
        }
        notified.retainAll(currentlyDelayed.keySet());
        var newly = new ArrayList<DelayedEvent>();
        for (var entry : currentlyDelayed.entrySet()) {
            if (notified.add(entry.getKey())) {
                newly.add(new DelayedEvent(entry.getKey(), entry.getValue()));
                statuses.rememberStatus(new PersistedOutputStatus(entry.getKey(), StatusKind.DELAYED,
                                entry.getValue().idleTicks(), entry.getValue().typicalDurationTicks(), tick));
            }
        }
        if (notified.isEmpty()) {
            delayedNotified.remove(scope);
        }
        return List.copyOf(newly);
    }

    List<ProfileKey> pollResolvedDelayed(Object scope) {
        if (scope == null) {
            return List.of();
        }
        var resolved = delayedResolved.remove(scope);
        if (resolved == null) {
            return List.of();
        }
        return List.copyOf(resolved);
    }

    /**
     * Whether any scope still reports the key as delayed (not yet resolved).
     * Used to keep an identical output's plate when one CPU/network finishes
     * or recovers while another still needs red.
     */
    boolean isDelayed(ProfileKey key) {
        if (!delayedEnabled || key == null) {
            return false;
        }
        for (var notified : delayedNotified.values()) {
            if (notified.contains(key)) {
                return true;
            }
        }
        return false;
    }

    Set<ProfileKey> delayedKeys(Object scope) {
        return delayedEnabled ? Set.copyOf(delayedNotified.getOrDefault(scope, Set.of())) : Set.of();
    }
}
