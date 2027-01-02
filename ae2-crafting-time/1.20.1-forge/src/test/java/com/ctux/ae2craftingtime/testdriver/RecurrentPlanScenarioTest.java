package com.ctux.ae2craftingtime.testdriver;

import static com.ctux.ae2craftingtime.testdriver.RecurrentPlanScenario.Route.CONTINUE;
import static com.ctux.ae2craftingtime.testdriver.RecurrentPlanScenario.Route.VISIT_GRID;
import static com.ctux.ae2craftingtime.testdriver.RecurrentPlanScenario.Route.WAIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecurrentPlanScenarioTest {
    private static final UUID PLAYER = new UUID(1, 2);

    private static RecurrentPlanControl.State state(boolean ready, String phase) {
        return new RecurrentPlanControl.State(
                ready, "epoch", 0, "", phase, 1, 2, 3, PLAYER.toString(), true, "alpha", 1, 1);
    }

    @Test
    void aStaleObservationCannotConsumeTheOnlyGridVisit() {
        var run = new RecurrentPlanScenario(new RecurrentPlanFixture(null), true, true);
        var grid = state(true, "grid");
        assertEquals(WAIT, run.route(state(false, "grid"), "epoch", PLAYER, "alpha"));
        assertEquals(WAIT, run.route(grid, "old", PLAYER, "alpha"));
        assertEquals(WAIT, run.route(grid, "epoch", null, "alpha"));
        assertEquals(WAIT, run.route(grid, "epoch", new UUID(3, 4), "alpha"));
        assertEquals(WAIT, run.route(grid, "epoch", PLAYER, "other"));
        assertEquals(CONTINUE, run.route(state(true, "initial"), "epoch", PLAYER, "alpha"));
        assertTrue(run.usesWireless());
        assertEquals(VISIT_GRID, run.route(grid, "epoch", PLAYER, "alpha"));
        assertFalse(run.usesWireless());
        assertEquals(CONTINUE, run.route(grid, "epoch", PLAYER, "alpha"));
        assertEquals(" recurrence=0 sort=0", run.checkpoint());
    }

    @Test
    void preservesCheckOrderAndWarningFailure() {
        assertEquals(
                List.of(
                        "recurrent-row",
                        "red-warning-style",
                        "recurrent-tooltip",
                        "unchanged-quantity",
                        "layout",
                        "variant-clear"),
                StandardAe2Scenario.CHECKS.get("recurrent-plan"));
        RecurrentPlanScenario.checkLabel(null);
        RecurrentPlanScenario.checkLabel(label("Missing 2", List.of("2"), 0xFF5555, false));
        for (var bad :
                List.of(
                        label("Missing 2", List.of("2"), 0xFF5555, true),
                        label("Missing 2", List.of("2"), null, false),
                        label("Missing 2", List.of(), 0xFF5555, false),
                        label("Missing 3", List.of("2"), 0xFF5555, false))) {
            var failure =
                    assertThrows(
                            IllegalStateException.class,
                            () -> RecurrentPlanScenario.checkLabel(bad));
            assertEquals(
                    "Recurrence label lost its red warning style or amount", failure.getMessage());
        }
    }

    private static UiSnapshot.ObservedText label(
            String text, List<String> arguments, Integer color, boolean bold) {
        return new UiSnapshot.ObservedText(
                "text.ae2craftingtime.plan.recurrent", text, arguments, null, color, bold);
    }
}
