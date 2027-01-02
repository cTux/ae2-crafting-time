package com.ctux.ae2craftingtime.testdriver;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import appeng.menu.me.crafting.CraftingStatusEntry;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class UiObservationLifecycleTest {
    @AfterEach
    void reset() {
        UiObservationStore.reset();
    }

    @Test
    void callbacksAfterClosingTheObservedScreenCannotRetainAnotherFrame() {
        UiObservationStore.reset();
        assertDoesNotThrow(
                () -> {
                    UiObservationStore.rows(null, 0);
                    UiObservationStore.description((CraftingPlanSummaryEntry) null, null);
                    UiObservationStore.description((CraftingStatusEntry) null, null);
                    UiObservationStore.tooltip((CraftingPlanSummaryEntry) null, null);
                    UiObservationStore.tooltip((CraftingStatusEntry) null, null);
                    UiObservationStore.text(null, null, 0, 0, 0, 0);
                    UiObservationStore.nativeTitle(null, "TTC: 1s", 0, 0, 0, 0, null, false);
                    UiObservationStore.fill(null, 0, 0, 0, 0, 0);
                    UiObservationStore.beginCpuCards(null, 0);
                    UiObservationStore.cpuCard(null, 0, 0, 0, 0, 0);
                    UiObservationStore.finish(null);
                    UiObservationStore.treeNode(null, null, 0, 0);
                    UiObservationStore.clearWirelessTooltip();
                });
        assertNull(UiObservationStore.latest());
        assertEquals(List.of(), UiObservationStore.wirelessTooltip());
    }

    @Test
    void anEmptyRecordedDescriptionFallsBackToTextInsideTheRow() {
        var cell = new Rect(10, 20, 60, 22);
        var text = new UiSnapshot.ObservedText("literal", "1s", List.of(), new Rect(12, 22, 8, 6));
        assertEquals(
                List.of(text),
                UiObservationStore.rowDescription(
                        java.util.Map.of("output", List.of()), List.of(text), "output", cell));
    }

    @Test
    void fallbackDescriptionsIgnoreTextWithoutGeometryAndTextOutsideTheRow() {
        var cell = new Rect(10, 20, 60, 22);
        var inside =
                new UiSnapshot.ObservedText("literal", "1s", List.of(), new Rect(12, 22, 8, 6));
        var outside =
                new UiSnapshot.ObservedText(
                        "literal", "other row", List.of(), new Rect(80, 22, 8, 6));
        var unlocated = new UiSnapshot.ObservedText("literal", "unknown row", List.of(), null);
        assertEquals(
                List.of(inside),
                UiObservationStore.rowDescription(
                        java.util.Map.of(), List.of(unlocated, outside, inside), "output", cell));
        assertEquals(
                List.of(),
                UiObservationStore.rowDescription(
                        java.util.Map.of("output", List.of()),
                        List.of(unlocated, outside),
                        "output",
                        cell));
    }
}
