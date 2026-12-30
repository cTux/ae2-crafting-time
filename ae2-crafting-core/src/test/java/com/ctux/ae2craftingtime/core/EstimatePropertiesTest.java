package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class EstimatePropertiesTest {
    static IntStream seeds() {
        return IntStream.range(113900, 113964);
    }

    @ParameterizedTest(name = "seed={0}")
    @MethodSource("seeds")
    void finiteRatesPreserveUnitsAndConfidence(int seed) {
        var random = new Random(seed);
        double rate = Math.scalb(1 + random.nextDouble(), random.nextInt(81) - 40);
        boolean reliable = random.nextBoolean();
        var stats = stats(rate, reliable);
        long amount = random.nextLong(1, Long.MAX_VALUE);
        assertTrue(TimeEstimate.milliseconds(0, stats).isEmpty());
        for (long quantity : List.of(1L, amount, Long.MAX_VALUE)) {
            var estimate = TimeEstimate.milliseconds(quantity, stats).orElseThrow();
            double expected = Math.min(Long.MAX_VALUE, quantity * 1000.0 / rate);
            assertEquals(expected, estimate.durationMs(), 2 * Math.ulp(expected));
            assertEquals(reliable, estimate.reliable());
            var partial = TimeEstimate.total(List.of(Optional.of(estimate), Optional.empty()));
            assertEquals(Optional.of(new TtcEstimate(estimate.durationMs(), false)), partial);
        }
    }

    @Test
    void overflowLeavesOnlyTheKnownPartOfTheTotal() {
        var slow = stats(1e-305, true);
        var known = TimeEstimate.milliseconds(1, slow);
        var overflow = TimeEstimate.milliseconds(2, slow);
        assertEquals((double) Long.MAX_VALUE, known.orElseThrow().durationMs());
        assertTrue(overflow.isEmpty());
        assertTrue(TimeEstimate.total(List.of(overflow)).isEmpty());
        assertEquals(
                Optional.of(new TtcEstimate(known.get().durationMs(), false)),
                TimeEstimate.total(List.of(known, overflow)));
    }

    private static ProfileStats stats(double rate, boolean reliable) {
        return new ProfileStats(4, 20, rate / 20, rate, 20, ProfileUnit.ITEM, reliable);
    }

    @ParameterizedTest(name = "seed={0}")
    @MethodSource("seeds")
    void savedGraphsRetainProgressAndRejectDamage(int seed) {
        var random = new Random(seed);
        var job = new UUID(random.nextLong(), random.nextLong());
        var graph = graph(random, seed % 2 == 0);
        var before = graph.snapshot().orElseThrow();
        var bytes = CraftingJobEstimateCodec.encode(job, graph).orElseThrow();
        var saved = CraftingJobEstimateCodec.decode(bytes).orElseThrow();
        assertEquals(job, saved.jobId());
        assertEquals(before, saved.graph());
        var restored = CraftingJobEstimate.restore(saved.graph());
        assertEquals(estimate(graph), estimate(restored));
        restored.complete(before.root(), Long.MAX_VALUE);
        assertEquals(0L, restored.snapshot().orElseThrow().remainingAmounts().get(before.root()));

        assertRejected(Arrays.copyOf(bytes, random.nextInt(bytes.length)));
        assertRejected(Arrays.copyOf(bytes, bytes.length + 1));
        assertEquals(before, graph.snapshot().orElseThrow());
    }

    private static void assertRejected(byte[] damaged) {
        var original = damaged.clone();
        assertTrue(CraftingJobEstimateCodec.decode(damaged).isEmpty());
        var recovery = new CraftingJobRecovery(new CraftingJobRecovery.Lifecycle());
        recovery.read(damaged, null);
        assertFalse(recovery.hasPending());
        assertArrayEquals(original, damaged);
    }

    private static Optional<TtcEstimate> estimate(CraftingJobEstimate graph) {
        return graph.remainingEstimate(
                (key, amount) ->
                        key.outputId().equals("test:1")
                                ? Optional.empty()
                                : Optional.of(new TtcEstimate(amount, true)));
    }

    private static CraftingJobEstimate graph(Random random, boolean cyclic) {
        int size = random.nextInt(2, 13);
        var keys =
                IntStream.range(0, size)
                        .mapToObj(i -> new ProfileKey("network", "test:" + i))
                        .toList();
        var amounts = new HashMap<ProfileKey, Long>();
        var edges = new HashMap<ProfileKey, Set<ProfileKey>>();
        for (int i = 0; i < size; i++) {
            var key = keys.get(i);
            amounts.put(
                    key,
                    switch (random.nextInt(4)) {
                        case 0 -> 0L;
                        case 1 -> Long.MAX_VALUE;
                        default -> random.nextLong(Long.MAX_VALUE);
                    });
            var children = new HashSet<ProfileKey>();
            for (int j = i + 1; j < size; j++) {
                if (random.nextBoolean()) children.add(keys.get(j));
            }
            if (cyclic && i < 2) children.add(keys.get(1 - i));
            if (!children.isEmpty()) edges.put(key, children);
        }
        return new CraftingJobEstimate(
                keys.get(0),
                amounts,
                new CraftingJobEstimate.DependencyGraph(edges, random.nextBoolean()));
    }
}
