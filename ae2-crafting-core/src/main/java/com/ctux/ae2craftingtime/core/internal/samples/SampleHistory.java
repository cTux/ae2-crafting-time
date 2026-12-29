package com.ctux.ae2craftingtime.core.internal.samples;

import com.ctux.ae2craftingtime.core.PersistedCraftSample;
import com.ctux.ae2craftingtime.core.PersistedOutputSamples;
import com.ctux.ae2craftingtime.core.ProfileAmounts;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.ProfileStats;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.core.ServerConfig;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Owns tick-batched completions, retained samples, cached stats and persistence updates. */
public final class SampleHistory {
    private int maxSamples;
    private double outlierMultiplier;
    private final Map<ProfileKey, CompletionInterval> completionIntervals = new HashMap<>();
    private final Set<ProfileKey> dirtySampleKeys = new HashSet<>();
    private final Map<ProfileKey, Long> retainedTailTicks = new HashMap<>();
    private final Map<ProfileKey, ArrayDeque<CraftSample>> samples = new HashMap<>();
    private final Map<ProfileKey, ProfileStats> statistics = new HashMap<>();
    private final Set<ProfileKey> changedHistories = new HashSet<>();
    private long newestEventTick = Long.MIN_VALUE;
    private final Predicate<ProfileKey> hasPending;

    public SampleHistory(int maxSamples, double outlierMultiplier, Predicate<ProfileKey> hasPending) {
        this.hasPending = hasPending;
        if (maxSamples <= 0) {
            throw new IllegalArgumentException("maxSamples must be positive");
        }
        if (!Double.isFinite(outlierMultiplier) || outlierMultiplier < 1.0) {
            throw new IllegalArgumentException("outlierMultiplier must be finite and at least 1");
        }
        this.maxSamples = maxSamples;
        this.outlierMultiplier = outlierMultiplier;
    }

    public void configure(ServerConfig config) {
        statistics.clear();
        changedHistories.addAll(samples.keySet());
        maxSamples = config.maxSamples();
        outlierMultiplier = config.outlierMultiplier();
        for (var queue : samples.values()) trim(queue);
    }

    public void resetIntervals() {
        completionIntervals.clear();
        dirtySampleKeys.clear();
        retainedTailTicks.clear();
        newestEventTick = Long.MIN_VALUE;
    }

    public void start(ProfileKey key, ProfileUnit unit, long tick) {
        completionIntervals.computeIfAbsent(key, ignored -> new CompletionInterval(unit, tick));
    }

    public void discardEmptyInterval(ProfileKey key) {
        var interval = completionIntervals.get(key);
        if (interval.returnedAmount == 0) completionIntervals.remove(key);
    }

    public boolean flushCompletedSamples() {
        if (dirtySampleKeys.isEmpty()) {
            return false;
        }
        var changed = false;
        for (var key : List.copyOf(dirtySampleKeys)) {
            var interval = completionIntervals.get(key);
            if (interval != null && interval.returnedAmount > 0) {
                finalizeInterval(key, interval);
            }
            changed = true;
        }
        dirtySampleKeys.clear();
        return changed;
    }

    public Optional<ProfileStats> stats(ProfileKey key) {
        var queue = samples.get(key);
        if (queue == null) {
            return Optional.empty();
        }
        return Optional.of(statistics.computeIfAbsent(key, ignored -> SampleStatistics.calculate(queue, outlierMultiplier)));
    }

    public boolean clearSamples(ProfileKey key) {
        statistics.remove(key);
        changedHistories.add(key);
        var cleared = samples.remove(key) != null;
        completionIntervals.remove(key);
        dirtySampleKeys.remove(key);
        retainedTailTicks.remove(key);
        return cleared;
    }

    public void recordJob(ProfileKey key, ProfileUnit unit, long amount, long elapsedNanos) {
        addSample(key, new CraftSample(amount, unit, Math.max(1, elapsedNanos / 50_000_000L)));
    }

    private void addSample(ProfileKey key, CraftSample sample) {
        statistics.remove(key);
        changedHistories.add(key);
        var queue = samples.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        queue.addLast(sample);
        trim(queue);
    }

    private void trim(ArrayDeque<CraftSample> queue) {
        while (queue.size() > maxSamples) queue.removeFirst();
    }

    public List<PersistedOutputSamples> snapshotSamples() {
        var snapshot = new ArrayList<PersistedOutputSamples>();
        for (var key : samples.keySet()) snapshot.add(snapshotSamples(key));
        return snapshot;
    }

    /** Empty sample lists are deletions. Independent of interval flush and stats-cache invalidation. */
    public List<PersistedOutputSamples> takeChangedSamples() {
        var updates = new ArrayList<PersistedOutputSamples>(changedHistories.size());
        for (var key : changedHistories) updates.add(snapshotSamples(key));
        changedHistories.clear();
        return updates;
    }

    private PersistedOutputSamples snapshotSamples(ProfileKey key) {
        var persisted = new ArrayList<PersistedCraftSample>();
        var unit = ProfileUnit.ITEM;
        for (var sample : samples.getOrDefault(key, new ArrayDeque<>())) {
            unit = sample.unit;
            persisted.add(new PersistedCraftSample(sample.amount, sample.durationTicks));
        }
        return new PersistedOutputSamples(key, unit, persisted);
    }

    public void loadSamples(List<PersistedOutputSamples> persisted) {
        statistics.clear();
        changedHistories.addAll(samples.keySet());
        samples.clear();
        resetIntervals();
        for (var output : persisted) {
            if (output == null || output.key() == null || output.unit() == null) {
                continue;
            }
            output = ProfileAmounts.migrate(output);
            for (var sample : output.samples()) {
                if (PersistedCraftSample.valid(sample.amount(), sample.durationTicks())) {
                    addSample(output.key(), new CraftSample(sample.amount(), output.unit(), sample.durationTicks()));
                }
            }
        }
    }

    public void advanceTick(ProfileKey key, long tick) {
        if (tick > newestEventTick) {
            retainedTailTicks.clear();
            newestEventTick = tick;
        }
        var interval = completionIntervals.get(key);
        if (interval == null) {
            return;
        }
        if (tick < interval.anchorTick || interval.returnTick != null && tick < interval.returnTick) {
            completionIntervals.put(key, new CompletionInterval(interval.unit, tick));
            dirtySampleKeys.remove(key);
            retainedTailTicks.remove(key);
            return;
        }
        if (interval.returnTick != null && tick > interval.returnTick) {
            finalizeInterval(key, interval);
            dirtySampleKeys.add(key);
        }
        var tailTick = retainedTailTicks.get(key);
        if (tailTick != null && tick > tailTick) {
            retainedTailTicks.remove(key);
        }
    }

    public void recordCompleted(ProfileKey key, long amount, long tick) {
        var tailTick = retainedTailTicks.get(key);
        if (tailTick != null) {
            statistics.remove(key);
            changedHistories.add(key);
            var queue = samples.get(key);
            var tail = queue.removeLast();
            try {
                queue.addLast(new CraftSample(Math.addExact(tail.amount, amount), tail.unit, tail.durationTicks));
            } catch (ArithmeticException ignored) {
                if (queue.isEmpty()) {
                    samples.remove(key);
                }
                retainedTailTicks.remove(key);
                if (hasPending.test(key)) {
                    completionIntervals.put(key, new CompletionInterval(tail.unit, tick));
                } else {
                    completionIntervals.remove(key);
                }
            }
            dirtySampleKeys.add(key);
            if (!hasPending.test(key)) {
                completionIntervals.remove(key);
            }
            return;
        }
        var interval = completionIntervals.get(key);
        try {
            interval.returnedAmount = Math.addExact(interval.returnedAmount, amount);
            interval.returnTick = tick;
            dirtySampleKeys.add(key);
        } catch (ArithmeticException ignored) {
            if (hasPending.test(key)) {
                completionIntervals.put(key, new CompletionInterval(interval.unit, tick));
            } else {
                completionIntervals.remove(key);
            }
            dirtySampleKeys.add(key);
        }
    }

    private void finalizeInterval(ProfileKey key, CompletionInterval interval) {
        var returnTick = interval.returnTick;
        addSample(key, new CraftSample(interval.returnedAmount, interval.unit,
                Math.max(1, returnTick - interval.anchorTick)));
        retainedTailTicks.put(key, returnTick);
        if (hasPending.test(key)) {
            interval.anchorTick = returnTick;
            interval.returnTick = null;
            interval.returnedAmount = 0;
        } else {
            completionIntervals.remove(key);
        }
    }

    private static final class CompletionInterval {
        private final ProfileUnit unit;
        private long anchorTick;
        private Long returnTick;
        private long returnedAmount;

        private CompletionInterval(ProfileUnit unit, long startedTick) {
            this.unit = unit;
            this.anchorTick = startedTick;
        }
    }

    record CraftSample(long amount, ProfileUnit unit, long durationTicks) {
    }
}
