package com.ctux.ae2craftingtime.core;

import com.ctux.ae2craftingtime.core.CraftProfiler.WaitingState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/** Stores fallback statuses for reloads. Live waiting and pending work take precedence. */
final class OutputStatusHistory {
    private final Map<ProfileKey, PersistedOutputStatus> rememberedStatuses = new HashMap<>();
    private boolean statusesDirty = true;

    void markDirty() {
        statusesDirty = true;
    }

    void clear() {
        statusesDirty |= !rememberedStatuses.isEmpty();
        rememberedStatuses.clear();
    }

    void rememberStatus(PersistedOutputStatus status) {
        // Older saves can contain a power failure that has already ended.
        if (status == null || status.kind() == StatusKind.NO_POWER) {
            return;
        }
        statusesDirty |= !status.equals(rememberedStatuses.put(status.key(), status));
    }

    void rememberBlockReason(ProfileKey key, CraftingBlockReason reason, long tick) {
        if (reason != CraftingBlockReason.NO_PROVIDER) {
            return;
        }
        var previous = rememberedStatuses.get(key);
        if (previous == null || previous.kind() != StatusKind.NO_PROVIDER) {
            rememberStatus(new PersistedOutputStatus(key, StatusKind.NO_PROVIDER, 0, 0, tick));
        }
    }

    /**
     * Snapshot remembered statuses plus currently waiting keys for the world
     * save. Live data always wins on display; this is only the fallback shown
     * after a reload until fresh observations arrive.
     */
    Optional<List<PersistedOutputStatus>> takeChangedStatuses(Iterable<WaitingState> waiting) {
        if (!statusesDirty) return Optional.empty();
        statusesDirty = false;
        return Optional.of(snapshotStatuses(waiting));
    }

    void forgetStatus(ProfileKey key) {
        statusesDirty |= rememberedStatuses.remove(key) != null;
    }

    List<PersistedOutputStatus> snapshotStatuses(Iterable<WaitingState> waiting) {
        var snapshot = new HashMap<>(rememberedStatuses);
        for (var state : waiting) {
            for (var key : state.keys()) {
                snapshot.putIfAbsent(key,
                        new PersistedOutputStatus(key, StatusKind.WAITING, 0, 0, state.acceptedAtTick()));
            }
        }
        return List.copyOf(snapshot.values());
    }

    void restoreStatuses(List<PersistedOutputStatus> statuses) {
        statusesDirty = true;
        rememberedStatuses.clear();
        if (statuses == null) {
            return;
        }
        statuses.forEach(this::rememberStatus);
    }

    /**
     * Remembered DELAYED diagnostic for display when no live pending exists
     * for the key. Live observations always win: any pending craft means the
     * live stall check (or its absence) is authoritative.
     */
    Optional<StallDiagnostic> rememberedStall(ProfileKey key, boolean hasPending) {
        if (key == null) {
            return Optional.empty();
        }
        var remembered = rememberedStatuses.get(key);
        if (remembered == null || remembered.kind() != StatusKind.DELAYED || hasPending) {
            return Optional.empty();
        }
        return Optional.of(new StallDiagnostic(remembered.idleTicks(), remembered.typicalDurationTicks(), 0, 0, 0));
    }

    OptionalLong rememberedWaitingTicks(ProfileKey key, long tick, boolean hasPending) {
        if (key == null) {
            return OptionalLong.empty();
        }
        var remembered = rememberedStatuses.get(key);
        if (remembered == null || remembered.kind() != StatusKind.WAITING || hasPending) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(Math.max(0, tick - remembered.acceptedAtTick()));
    }

    Map<ProfileKey, CraftingBlockReason> rememberedReasons(Map<ProfileKey, ?> livePending) {
        var reasons = new HashMap<ProfileKey, CraftingBlockReason>();
        for (var status : rememberedStatuses.values()) {
            if (livePending != null && livePending.containsKey(status.key())) {
                continue;
            }
            if (status.kind() == StatusKind.NO_PROVIDER) {
                reasons.put(status.key(), CraftingBlockReason.NO_PROVIDER);
            }
        }
        return reasons;
    }
}
