package com.ctux.ae2craftingtime.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class EstimateTextBoundaryTest {
    @Test
    void compactHoursSwitchToScientificNotationAtTenMillionHours() {
        var lastWhole = new TtcEstimate(9_999_999L * 3_600_000, true);
        var threshold = new TtcEstimate(10_000_000L * 3_600_000, false);

        assertEquals(Optional.of("~9999999h"), TimeEstimate.compactTotalHours(lastWhole));
        assertEquals(Optional.of("~1.00e07h?"), TimeEstimate.compactTotalHours(threshold));
    }

    @Test
    void chatAcceptsExactlyThirtyTwoCharactersOfNumericMetadata() {
        var value = "1." + "0".repeat(30);
        var key = TtcChatEstimate.UNRELIABLE;

        assertEquals(
                Optional.of(new TtcEstimate(1, false)),
                TtcChatEstimate.read(key, new Object[] {"fallback", value}));
        assertTrue(TtcChatEstimate.read(key, new Object[] {"fallback", value + "0"}).isEmpty());
    }
}
