package com.ctux.ae2craftingtime.core.internal.samples;

import com.ctux.ae2craftingtime.core.ProfileStats;
import com.ctux.ae2craftingtime.core.ProfileUnit;
import com.ctux.ae2craftingtime.core.internal.samples.SampleHistory.CraftSample;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Calculates displayed averages and weighted throughput from retained samples. */
final class SampleStatistics {
    private SampleStatistics() {
    }

    static ProfileStats calculate(ArrayDeque<CraftSample> queue, double outlierMultiplier) {
        double durationTotal = 0;
        long lastDuration = 0;
        var filtered = filteredSamples(queue, outlierMultiplier);
        var sampleDurationTicks = new ArrayList<Long>(queue.size());
        var sampleAmounts = new ArrayList<Long>(queue.size());
        double weightedDurationTotal = 0;
        double weightedAmountTotal = 0;
        double weight = 1;
        ProfileUnit unit = null;

        for (var sample : queue) {
            durationTotal += sample.durationTicks();
            lastDuration = sample.durationTicks();
            sampleDurationTicks.add(sample.durationTicks());
            sampleAmounts.add(sample.amount());
            unit = sample.unit();
        }
        for (var sample : filtered) {
            weightedDurationTotal += sample.durationTicks() * weight;
            weightedAmountTotal += sample.amount() * weight;
            weight++;
        }

        var averageDuration = durationTotal / queue.size();
        var amountPerTick = weightedAmountTotal / weightedDurationTotal;
        return new ProfileStats(
                queue.size(),
                averageDuration,
                amountPerTick,
                amountPerTick * 20.0,
                lastDuration,
                unit,
                queue.size() >= 3 && filtered.size() == queue.size(),
                filtered.size(),
                outlierMultiplier,
                sampleDurationTicks,
                sampleAmounts);
    }

    private static List<CraftSample> filteredSamples(ArrayDeque<CraftSample> queue, double outlierMultiplier) {
        if (queue.size() < 5) {
            return List.copyOf(queue);
        }

        var samples = List.copyOf(queue);
        var durationsPerUnit = new ArrayList<Double>(samples.size());
        // Judge outliers at the same 5ms minimum shown to players.
        for (var sample : samples) {
            durationsPerUnit.add(Math.max(0.1, (double) sample.durationTicks() / sample.amount()));
        }
        durationsPerUnit.sort(Double::compare);
        var median = durationsPerUnit.get(durationsPerUnit.size() / 2);
        var filtered = new ArrayList<CraftSample>();
        for (var sample : samples) {
            var durationPerUnit = Math.max(0.1, (double) sample.durationTicks() / sample.amount());
            if (durationPerUnit >= median / outlierMultiplier && durationPerUnit <= median * outlierMultiplier) {
                filtered.add(sample);
            }
        }
        return filtered;
    }
}
