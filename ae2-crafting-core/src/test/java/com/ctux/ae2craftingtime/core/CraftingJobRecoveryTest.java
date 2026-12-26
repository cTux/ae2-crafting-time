package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CraftingJobRecoveryTest {
    @Test void quickOffOnChangesTrinityJobStampWithoutBackendTick() {
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        var server = new Object();
        lifecycle.begin(server);
        lifecycle.ready(server);
        var oldJob = lifecycle.stamp(OptionFeature.DATA_ENERGISTICS_TRINITY);
        var unaffected = lifecycle.stamp(OptionFeature.ADVANCED_AE);
        lifecycle.disable(OptionFeature.DATA_ENERGISTICS_TRINITY);
        assertNotEquals(oldJob, lifecycle.stamp(OptionFeature.DATA_ENERGISTICS_TRINITY));
        assertEquals(unaffected, lifecycle.stamp(OptionFeature.ADVANCED_AE));
        var freshJob = lifecycle.stamp(OptionFeature.DATA_ENERGISTICS_TRINITY);
        assertEquals(freshJob, lifecycle.stamp(OptionFeature.DATA_ENERGISTICS_TRINITY));
        lifecycle.disable(OptionFeature.PROFILING);
        assertNotEquals(freshJob, lifecycle.stamp(OptionFeature.DATA_ENERGISTICS_TRINITY));
    }
    private static final UUID JOB = UUID.fromString("a49302d3-6630-493a-932e-41cf90a594cf");
    private static final ProfileKey ROOT = new ProfileKey("network", "minecraft:stone");

    private static byte[] saved() {
        return CraftingJobEstimateCodec.encode(JOB,
                new CraftingJobEstimate(ROOT, Map.of(ROOT, 5L), Map.of())).orElseThrow();
    }

    @Test
    void detachedCpuSavesLiveGraphWithItsRecordedNetworkAndStillChecksJobOutput() {
        var graph = new CraftingJobEstimate(ROOT, Map.of(ROOT, 5L), Map.of());
        assertArrayEquals(saved(), CraftingJobRecovery.saveLive(JOB, graph, ROOT.outputId(), null).orElseThrow());
        assertArrayEquals(saved(), CraftingJobRecovery.saveLive(JOB, graph, ROOT.outputId(), ROOT.networkId())
                .orElseThrow());
        assertTrue(CraftingJobRecovery.saveLive(JOB, graph, "minecraft:glass", null).isEmpty());
        assertTrue(CraftingJobRecovery.saveLive(JOB, graph, ROOT.outputId(), "foreign-network").isEmpty());
        assertTrue(CraftingJobRecovery.saveLive(null, graph, ROOT.outputId(), null).isEmpty());
        assertTrue(CraftingJobRecovery.saveLive(JOB, null, ROOT.outputId(), null).isEmpty());
        assertTrue(CraftingJobRecovery.saveLive(JOB, graph, null, null).isEmpty());
        assertTrue(CraftingJobRecovery.saveLive(JOB,
                new CraftingJobEstimate(null, Map.of(), Map.of()), ROOT.outputId(), null).isEmpty());
    }

    @Test
    void restartedProcessAttachesSavedJobAndUsesTheRestoredWorldClock() {
        var firstServer = new Object();
        var firstClock = new TrackedWorldClock<long[]>();
        var firstWorld = new long[] { 1_000_000 };
        firstClock.bind(firstWorld, firstServer);
        assertEquals(1_000_000, firstClock.now(firstServer, world -> world[0]).orElseThrow());
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(firstServer);
        var staleRecovery = new CraftingJobRecovery(lifecycle);
        staleRecovery.read(saved(), OptionFeature.NEO_ECO);
        lifecycle.stop(firstServer);

        var restartedServer = new Object();
        lifecycle.begin(restartedServer);
        var restored = new CraftingJobRecovery(lifecycle);
        restored.read(saved(), OptionFeature.NEO_ECO);
        assertTrue(firstClock.now(restartedServer, world -> world[0]).isEmpty());
        assertTrue(staleRecovery.attach(restartedServer, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        assertTrue(restored.attach(restartedServer, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        lifecycle.ready(restartedServer);
        var graph = restored.attach(restartedServer, JOB, ROOT.outputId(), ROOT.networkId(), true).orElseThrow();
        assertEquals(5L, graph.snapshot().orElseThrow().remainingAmounts().get(ROOT));

        long processTickAfterRestart = 0; // Unlike the persisted world's game time, AE2's process counter reset.
        var newWorld = new long[] { 1_000_500 };
        var newClock = new TrackedWorldClock<long[]>();
        newClock.bind(newWorld, restartedServer);
        var profiler = new CraftProfiler(10);
        profiler.setJobEstimate(graph, graph);
        profiler.start(ROOT, graph, 1, ProfileUnit.ITEM,
                newClock.now(restartedServer, world -> world[0]).orElseThrow());
        newWorld[0] += 20;
        profiler.complete(ROOT, graph, 1, newClock.now(restartedServer, world -> world[0]).orElseThrow());
        profiler.flushCompletedSamples();
        assertEquals(20, profiler.stats(ROOT).orElseThrow().lastDurationTicks());
        assertEquals(0, processTickAfterRestart);
        assertTrue(restored.attach(restartedServer, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
    }

    @Test
    void attachesExactlyOnceAfterStartupAndPreservesPendingSave() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        assertFalse(recovery.hasPending());
        recovery.read(saved(), null);
        assertTrue(recovery.hasPending());
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        assertArrayEquals(saved(), recovery.savePending(server, JOB, ROOT.outputId(), ROOT.networkId(), true)
                .orElseThrow());
        lifecycle.ready(server);
        assertEquals(5L, recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true)
                .orElseThrow().snapshot().orElseThrow().remainingAmounts().get(ROOT));
        assertFalse(recovery.hasPending());
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        assertTrue(recovery.savePending(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
    }

    @Test
    void acceptedOutputBeforeReadinessDiscardsOldAmounts() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), null);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        recovery.missedOutput();
        lifecycle.ready(server);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
    }

    @Test
    void identityNetworkOutputAndServerMustMatch() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        lifecycle.ready(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        for (int mismatch = 0; mismatch < 4; mismatch++) {
            recovery.read(saved(), null);
            var result = switch (mismatch) {
                case 0 -> recovery.attach(server, UUID.randomUUID(), ROOT.outputId(), ROOT.networkId(), true);
                case 1 -> recovery.attach(server, JOB, "minecraft:glass", ROOT.networkId(), true);
                case 2 -> recovery.attach(server, JOB, ROOT.outputId(), "other", true);
                default -> recovery.attach(new Object(), JOB, ROOT.outputId(), ROOT.networkId(), true);
            };
            assertTrue(result.isEmpty());
            assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        }
    }

    @Test
    void pendingSaveRejectsKnownIdentityMismatchAndBadLifecycle() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), OptionFeature.ADVANCED_AE);
        assertTrue(recovery.savePending(server, JOB, "minecraft:glass", ROOT.networkId(), true).isEmpty());
        recovery.read(saved(), OptionFeature.ADVANCED_AE);
        assertTrue(recovery.savePending(server, JOB, ROOT.outputId(), "other", true).isEmpty());
        recovery.read(saved(), OptionFeature.ADVANCED_AE);
        lifecycle.disable(OptionFeature.ADVANCED_AE);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        recovery.read(saved(), OptionFeature.ADVANCED_AE);
        lifecycle.reset();
        assertFalse(recovery.preservePendingTag(server, true));
        recovery.read(saved(), null);
        lifecycle.stop(server);
        assertTrue(recovery.savePending(server, JOB, null, null, true).isEmpty());
    }

    @Test
    void delayedRestorePreservesPendingTagThroughPreStartedSave() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        assertSame(server, lifecycle.server());
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), OptionFeature.AE2_LIGHTNING_TECH);
        assertTrue(recovery.preservePendingTag(server, true));
        assertArrayEquals(saved(), recovery.savePending(server, JOB, null, null, true).orElseThrow());
        assertTrue(recovery.attach(server, JOB, null, null, true).isEmpty());
        lifecycle.ready(new Object());
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        lifecycle.ready(server);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isPresent());
        assertFalse(recovery.preservePendingTag(server, true));
    }

    @Test
    void repeatedLegacyMalformedAndValidReadsReplaceOnlyPendingGraph() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        lifecycle.ready(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), null);
        recovery.read(null, null);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        recovery.read(saved(), null);
        recovery.read(new byte[] {1, 2}, null);
        assertTrue(recovery.savePending(server, JOB, null, null, true).isEmpty());
        recovery.read(saved(), null);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isPresent());
    }

    @Test
    void replacementWorldAndGlobalDisableCannotRevivePendingGraph() {
        var first = new Object();
        var second = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(first);
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), null);
        lifecycle.stop(second);
        assertTrue(recovery.preservePendingTag(first, true));
        lifecycle.begin(second);
        lifecycle.ready(second);
        assertTrue(recovery.attach(second, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        recovery.read(saved(), null);
        lifecycle.disable(OptionFeature.PROFILING);
        assertTrue(recovery.savePending(second, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        lifecycle.ready(second);
        assertTrue(recovery.attach(second, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        lifecycle.stop(second);
        assertNull(lifecycle.server());
    }

    @Test
    void disablingOneIntegrationLeavesOtherPendingScopesUnaffected() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        lifecycle.ready(server);
        var advanced = new CraftingJobRecovery(lifecycle);
        var neoEco = new CraftingJobRecovery(lifecycle);
        advanced.read(saved(), OptionFeature.ADVANCED_AE);
        neoEco.read(saved(), OptionFeature.NEO_ECO);
        lifecycle.disable(OptionFeature.ADVANCED_AE);
        assertTrue(advanced.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        assertTrue(neoEco.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isPresent());
        assertTrue(advanced.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
    }

    @Test
    void trinityLateAcceptedOutputAdvancesOnlyTheMatchingRestoredGraph() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), OptionFeature.DATA_ENERGISTICS_TRINITY);
        lifecycle.ready(server);
        var estimate = recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).orElseThrow();
        estimate.complete(ROOT, 2);
        assertEquals(3L, estimate.snapshot().orElseThrow().remainingAmounts().get(ROOT));
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        recovery.read(saved(), OptionFeature.DATA_ENERGISTICS_TRINITY);
        lifecycle.disable(OptionFeature.DATA_ENERGISTICS_TRINITY);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
    }

    @Test
    void readsWithoutALiveServerAndProfilerReloadNeverReviveRecovery() {
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.ready(null);
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), null);
        assertFalse(recovery.preservePendingTag(null, true));
        var server = new Object();
        lifecycle.begin(server);
        lifecycle.ready(server);
        recovery.read(saved(), null);
        lifecycle.ready(server);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        recovery.read(saved(), null);
        lifecycle.disable(null);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        recovery.read(saved(), null);
        lifecycle.begin(new Object());
        assertFalse(recovery.preservePendingTag(server, true));
    }

    @Test
    void missingIdentityDefersUntilPresentAndSaveRejectsOtherJobOrDisabledScope() {
        var server = new Object();
        var lifecycle = new CraftingJobRecovery.Lifecycle();
        lifecycle.begin(server);
        lifecycle.ready(server);
        var recovery = new CraftingJobRecovery(lifecycle);
        recovery.read(saved(), null);
        assertTrue(recovery.attach(server, null, ROOT.outputId(), ROOT.networkId(), true).isEmpty());
        assertTrue(recovery.attach(server, JOB, null, ROOT.networkId(), true).isEmpty());
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), null, true).isEmpty());
        assertTrue(recovery.preservePendingTag(server, true));
        assertTrue(recovery.savePending(server, UUID.randomUUID(), null, null, true).isEmpty());
        recovery.read(saved(), null);
        assertTrue(recovery.savePending(server, null, null, null, true).isEmpty());
        recovery.read(saved(), null);
        assertFalse(recovery.preservePendingTag(server, false));
        recovery.read(saved(), null);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), false).isEmpty());
        recovery.read(saved(), null);
        assertTrue(recovery.attach(server, JOB, ROOT.outputId(), ROOT.networkId(), true).isPresent());
    }
}
