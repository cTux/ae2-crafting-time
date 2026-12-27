package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class TimeEstimateTest {
    @Test
    void compactTotalsPreserveUncertaintyAndLeaveOrdinaryTimesAlone() {
        assertTrue(TimeEstimate.compactTotalHours(new TtcEstimate(3_599_999_999L, true)).isEmpty());
        assertEquals("~1000h", TimeEstimate.compactTotalHours(new TtcEstimate(3_600_000_000L, true)).orElseThrow());
        assertEquals("~1001h?", TimeEstimate.compactTotalHours(new TtcEstimate(3_600_000_001L, false)).orElseThrow());
        assertEquals("~2.56e12h?", TimeEstimate.compactTotalHours(new TtcEstimate(Long.MAX_VALUE, false)).orElseThrow());
    }

    @Test
    void fulfilledRequesterRowsDoNotBecomeUnknownPendingWork() {
        assertFalse(TimeEstimate.hasPendingAmount(0, java.util.OptionalLong.empty()));
        assertFalse(TimeEstimate.hasPendingAmount(-1, java.util.OptionalLong.of(0)));
        assertFalse(TimeEstimate.hasPendingAmount(10, java.util.OptionalLong.of(10)));
        assertFalse(TimeEstimate.hasPendingAmount(10, java.util.OptionalLong.of(20)));
        assertTrue(TimeEstimate.hasPendingAmount(10, java.util.OptionalLong.empty()));
        assertTrue(TimeEstimate.hasPendingAmount(10, java.util.OptionalLong.of(9)));
        var remainingRows = java.util.stream.Stream.of(0L, 1L)
                .filter(amount -> TimeEstimate.hasPendingAmount(amount, java.util.OptionalLong.of(0)))
                .map(amount -> Optional.of(new TtcEstimate(1, true))).toList();
        assertTrue(TimeEstimate.total(remainingRows).orElseThrow().instant());
        assertFalse(TimeEstimate.total(List.of(Optional.of(new TtcEstimate(1, true)), Optional.empty()))
                .orElseThrow().instant());
    }
    @Test
    void formatsDiagnosticTickDurations() {
        assertEquals("~12s", TimeEstimate.formatTicks(240));
        assertEquals("~1:01", TimeEstimate.formatTicks(1_201));
    }

    @Test
    void formatsRoundedUpEtaForWholeAmount() {
        var stats = new ProfileStats(4, 20, 0.5, 10.0, 20, ProfileUnit.ITEM);

        assertEquals("~8s", TimeEstimate.format(75, stats).orElseThrow());
    }

    @Test
    void formatsMinutesWithoutLeadingHour() {
        var stats = new ProfileStats(1, 20, 1, 1.0, 20, ProfileUnit.ITEM);

        assertEquals("~1:07", TimeEstimate.format(67, stats).orElseThrow());
    }

    @Test
    void formatsHoursWithoutLeadingZeros() {
        var stats = new ProfileStats(1, 20, 1, 1.0, 20, ProfileUnit.ITEM);

        assertEquals("~1000:00:00", TimeEstimate.format(3_600_000, stats).orElseThrow());
    }

    @Test
    void subsecondWorkKeepsMillisecondPrecision() {
        var stats = new ProfileStats(1, 20, 100, 100.0, 20, ProfileUnit.ITEM);

        assertEquals("10ms", TimeEstimate.format(1, stats).orElseThrow());
        assertEquals(10, TimeEstimate.milliseconds(1, stats).orElseThrow().durationMs());
    }

    @Test
    void marksLowConfidenceEta() {
        var stats = new ProfileStats(1, 20, 1, 1.0, 20, ProfileUnit.ITEM, false);

        assertEquals("~10s?", TimeEstimate.format(10, stats).orElseThrow());
    }

    @Test
    void invalidInputsHaveNoEstimate() {
        for (var rate : List.of(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0.0, -1.0)) {
            var stats = new ProfileStats(1, 20, 1, rate, 20, ProfileUnit.ITEM);
            assertFalse(TimeEstimate.milliseconds(10, stats).isPresent());
            assertFalse(TimeEstimate.format(10, stats).isPresent());
        }

        var stats = new ProfileStats(1, 20, 1, 1.0, 20, ProfileUnit.ITEM);
        for (var amount : List.of(0L, -1L)) {
            assertFalse(TimeEstimate.milliseconds(amount, stats).isPresent());
            assertFalse(TimeEstimate.format(amount, stats).isPresent());
        }
    }

    @Test
    void totalCraftEtaAddsKnownRows() {
        var total = TimeEstimate.formatTotal(List.of(Optional.of(new TtcEstimate(4000, true)), Optional.empty(),
                Optional.of(new TtcEstimate(9000, true))));

        assertEquals("~13s?", total.orElseThrow());
        assertFalse(TimeEstimate.formatTotal(List.of(Optional.empty())).isPresent());
    }

    @Test
    void nativeEtaNeedsMeasuredProgress() {
        assertFalse(TimeEstimate.hasMeasuredProgress(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertFalse(TimeEstimate.hasMeasuredProgress(1, 2));
        assertTrue(TimeEstimate.hasMeasuredProgress(Integer.MAX_VALUE, Integer.MAX_VALUE - 1));
    }

    @Test
    void negativeTicksFormatAsZero() {
        assertEquals("0ms", TimeEstimate.formatTicks(-1));
    }

    @Test
    void formatsPerUnitTicksWithoutLosingSmallOrFractionalValues() {
        assertEquals("500", TimeEstimate.formatSampleTicks(10).orElseThrow());
        assertEquals("2055", TimeEstimate.formatSampleTicks(41.1).orElseThrow());
        assertEquals("5", TimeEstimate.formatSampleTicks(1.0 / 16.0).orElseThrow());
        assertEquals("5", TimeEstimate.formatSampleTicks(0.001).orElseThrow());
        assertEquals("5", TimeEstimate.formatSampleTicks(0.0001).orElseThrow());
        assertFalse(TimeEstimate.formatSampleTicks(0).isPresent());
        assertFalse(TimeEstimate.formatSampleTicks(Double.POSITIVE_INFINITY).isPresent());
        assertFalse(TimeEstimate.formatSampleTicks(Double.NaN).isPresent());
    }

    @Test
    void floorsOnlyDisplayAndPreservesThresholdConfidenceAndAggregatePrecision() {
        assertEquals("5ms", TimeEstimate.format(new TtcEstimate(1, true)));
        assertEquals("5ms?", TimeEstimate.format(new TtcEstimate(1, false)));
        assertEquals("6ms", TimeEstimate.formatDuration(5.001));
        assertEquals("1000ms", TimeEstimate.formatDuration(999.1));
        assertEquals("~1s", TimeEstimate.formatDuration(1000));
        assertEquals("?", TimeEstimate.formatDuration(Double.NaN));
        assertEquals("?", TimeEstimate.formatDuration(-1));
        assertEquals("50ms", TimeEstimate.formatTicks(1));
        assertEquals("+50ms", TimeEstimate.formatSignedSeconds(0.05));
        assertEquals("-50ms", TimeEstimate.formatSignedSeconds(-0.05));
        assertEquals("+0ms", TimeEstimate.formatSignedSeconds(0));
        assertEquals("+1.00s", TimeEstimate.formatSignedSeconds(1));
        var sum = TimeEstimate.total(List.of(Optional.of(new TtcEstimate(1.1, true)),
                Optional.of(new TtcEstimate(1.2, true)))).orElseThrow();
        assertEquals(2.3, sum.durationMs(), 0.00001);
        assertTrue(sum.instant());
        assertFalse(TimeEstimate.total(List.of(Optional.of(new TtcEstimate(1, false))))
                .orElseThrow().reliable());
        assertTrue(TimeEstimate.total(List.of(Optional.of(new TtcEstimate(0, true)))).isEmpty());
        var huge = Optional.of(new TtcEstimate(Double.MAX_VALUE, true));
        assertEquals((double) Long.MAX_VALUE, huge.orElseThrow().durationMs());
        var capped = TimeEstimate.total(List.of(huge, huge)).orElseThrow();
        assertEquals((double) Long.MAX_VALUE, capped.durationMs());
        assertTrue(capped.reliable());
        assertFalse(TimeEstimate.format(capped).contains("-"));
        assertTrue(TimeEstimate.milliseconds(Long.MAX_VALUE,
                new ProfileStats(1, 1, 1, Double.MIN_VALUE, 1, ProfileUnit.ITEM)).isEmpty());
        assertTrue(TimeEstimate.formatSampleTicks(Double.MAX_VALUE).isEmpty());
        assertTrue(new TtcEstimate(5, true).instant());
        assertFalse(new TtcEstimate(5, false).instant());
        assertFalse(new TtcEstimate(0, true).instant());
        assertFalse(new TtcEstimate(5.01, true).instant());
        for (var invalid : List.of(Double.NaN, Double.POSITIVE_INFINITY, -1.0))
            assertThrows(IllegalArgumentException.class, () -> new TtcEstimate(invalid, true));
    }

    @Test
    void derivesPerUnitDetailsWithoutChangingRawSamples() {
        var stats = new ProfileStats(2, 95, 0.1, 2, 100, ProfileUnit.ITEM, true, 2, 4,
                List.of(90L, 100L), List.of(9L, 1L));

        assertEquals(10, stats.sampleTicksPerUnit(0).orElseThrow());
        assertEquals(100, stats.latestTicksPerUnit().orElseThrow());
        assertEquals(55, stats.averageTicksPerUnit().orElseThrow());
        assertFalse(stats.sampleTicksPerUnit(-1).isPresent());
        assertFalse(stats.sampleTicksPerUnit(2).isPresent());

        var unequal = new ProfileStats(1, 1, 1, 1, 1, ProfileUnit.ITEM, true, 1, 4,
                List.of(1L), List.of());
        assertFalse(unequal.averageTicksPerUnit().isPresent());
        assertFalse(unequal.latestTicksPerUnit().isPresent());

        var invalid = new ProfileStats(1, 1, 1, 1, 1, ProfileUnit.ITEM, true, 1, 4,
                List.of(0L), List.of(1L));
        assertFalse(invalid.averageTicksPerUnit().isPresent());

        var zeroAmount = new ProfileStats(1, 1, 1, 1, 1, ProfileUnit.ITEM, true, 1, 4,
                List.of(1L), List.of(0L));
        assertFalse(zeroAmount.sampleTicksPerUnit(0).isPresent());

        var mismatched = new ProfileStats(2, 1, 1, 1, 1, ProfileUnit.ITEM, true, 2, 4,
                List.of(1L), List.of(1L, 1L));
        assertFalse(mismatched.averageTicksPerUnit().isPresent());

        var missingDuration = new ProfileStats(1, 1, 1, 1, 1, ProfileUnit.ITEM, true, 1, 4,
                List.of(), List.of(1L));
        assertFalse(missingDuration.sampleTicksPerUnit(0).isPresent());
    }
}
