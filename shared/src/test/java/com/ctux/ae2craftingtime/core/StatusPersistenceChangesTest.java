package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StatusPersistenceChangesTest {
    @Test
    void repeatedDispatchDoesNotDirtyUnchangedWaitingRows() {
        var profiler = new CraftProfiler(10);
        var cpu = new Object();
        var started = new ProfileKey("test:started");
        var waiting = new ProfileKey("test:waiting");
        profiler.startWaiting(cpu, List.of(started, waiting), 0);
        profiler.start(started, cpu, 1, ProfileUnit.ITEM, 1);
        assertEquals(waiting, profiler.takeChangedStatuses().orElseThrow().get(0).key());
        for (int tick = 2; tick < 100; tick++) {
            profiler.start(started, cpu, 1, ProfileUnit.ITEM, tick);
            assertTrue(profiler.takeChangedStatuses().isEmpty());
        }
        profiler.start(waiting, cpu, 1, ProfileUnit.ITEM, 100);
        assertEquals(List.of(), profiler.takeChangedStatuses().orElseThrow());
        assertTrue(profiler.takeChangedStatuses().isEmpty());
    }

    @Test
    void unchangedPollsDoNotRebuildStatusesAndChangesCoalesce() {
        var profiler = new CraftProfiler(10);
        var key = new ProfileKey("test:output");
        var cpu = new Object();
        assertEquals(List.of(), profiler.takeChangedStatuses().orElseThrow());
        profiler.rememberStatus(new PersistedOutputStatus(key, StatusKind.WAITING, 0, 0, 1));
        profiler.rememberBlockReason(key, CraftingBlockReason.NO_PROVIDER, 10);
        assertEquals(10, profiler.takeChangedStatuses().orElseThrow().get(0).acceptedAtTick());
        for (int tick = 11; tick < 100; tick++) {
            profiler.rememberBlockReason(key, CraftingBlockReason.NO_PROVIDER, tick);
            profiler.pollNewlyDelayed(cpu, tick);
            assertTrue(profiler.takeChangedStatuses().isEmpty());
        }
        profiler.rememberBlockReason(key, CraftingBlockReason.NO_TARGET, 101);
        assertTrue(profiler.takeChangedStatuses().isEmpty());
        assertEquals(StatusKind.NO_PROVIDER, profiler.snapshotStatuses().get(0).kind());
        profiler.startWaiting(cpu, List.of(key), 110);
        profiler.start(key, cpu, 1, ProfileUnit.ITEM, 120);
        assertEquals(List.of(), profiler.takeChangedStatuses().orElseThrow());
        assertTrue(profiler.takeChangedStatuses().isEmpty());
        profiler.clearPending(cpu);
        assertTrue(profiler.takeChangedStatuses().isEmpty());
        profiler.startWaiting(cpu, List.of(key), 130);
        profiler.takeChangedStatuses();
        profiler.clearPending(cpu);
        assertEquals(List.of(), profiler.takeChangedStatuses().orElseThrow());
        profiler.setEnabled(false);
        profiler.takeChangedStatuses();
        profiler.setEnabled(false);
        assertTrue(profiler.takeChangedStatuses().isEmpty());
        profiler.restoreStatuses(null);
        assertEquals(List.of(), profiler.takeChangedStatuses().orElseThrow());
    }

    @Test
    void powerFailureDisappearsWhenLiveObservationEnds() {
        var profiler = new CraftProfiler(10);
        var cpu = new Object();
        var key = new ProfileKey("first-grid", "test:output");
        var outputs = Map.of(key, 1L);
        profiler.takeChangedStatuses();

        profiler.observeDispatchPower(cpu, "pattern", outputs, 10, 0, 50);
        var live = profiler.blockReasons(cpu, 50, Set.of());
        assertEquals(Map.of(key, CraftingBlockReason.NO_POWER), live);
        live.forEach((output, reason) -> profiler.rememberBlockReason(output, reason, 50));

        assertTrue(profiler.blockReasons(new Object(), 50, Set.of()).isEmpty());
        assertTrue(profiler.rememberedReasons(cpu).isEmpty());
        assertTrue(profiler.takeChangedStatuses().isEmpty());
        assertTrue(profiler.snapshotStatuses().isEmpty());
        assertTrue(profiler.blockReasons(cpu, 70, Set.of()).isEmpty());
        assertTrue(profiler.rememberedReasons(cpu).isEmpty());
    }

    @Test
    void restoreDropsLegacyPowerWarningAndKeepsProviderWarning() {
        var profiler = new CraftProfiler(10);
        var oldGrid = new ProfileKey("old-grid", "test:output");
        var otherGrid = new ProfileKey("other-grid", "test:output");
        var provider = new PersistedOutputStatus(otherGrid, StatusKind.NO_PROVIDER, 0, 0, 10);
        profiler.restoreStatuses(List.of(
                new PersistedOutputStatus(oldGrid, StatusKind.NO_POWER, 0, 0, 10), provider));

        assertEquals(Map.of(otherGrid, CraftingBlockReason.NO_PROVIDER), profiler.rememberedReasons());
        assertEquals(List.of(provider), profiler.takeChangedStatuses().orElseThrow());
    }
}
