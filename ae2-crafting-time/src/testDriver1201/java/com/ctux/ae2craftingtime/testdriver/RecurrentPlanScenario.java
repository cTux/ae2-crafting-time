package com.ctux.ae2craftingtime.testdriver;

import static com.ctux.ae2craftingtime.testdriver.StandardAe2Scenario.mark;
import static com.ctux.ae2craftingtime.testdriver.StandardAe2Scenario.recurrentBadgeMatches;

import appeng.client.gui.me.crafting.CraftConfirmScreen;
import com.ctux.ae2craftingtime.mc1201.TtcSortButton;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;

/** Client-thread state for one recurrent-plan run, including the connected rejoin. */
final class RecurrentPlanScenario {
    static final List<String> CHECKS =
            List.of(
                    "recurrent-row",
                    "red-warning-style",
                    "recurrent-tooltip",
                    "unchanged-quantity",
                    "layout",
                    "variant-clear");

    enum Route {
        WAIT,
        VISIT_GRID,
        CONTINUE
    }

    enum Step {
        WAIT,
        SORTED,
        HOVER,
        REPLAN,
        NEXT_CASE,
        CLOSE,
        DONE
    }

    private final boolean connectedDedicated;
    private final RecurrentPlanFixture fixture;
    private int sort;
    private boolean swapped;
    private boolean visited;
    private String capturedAction = "";
    private boolean rejoined;
    private boolean reconnectRequested;
    private boolean captured;

    private int caseIndex;
    private boolean serverVerified;
    private boolean hover;
    private final boolean addonRoute;
    private boolean wirelessOpened;

    RecurrentPlanScenario(
            RecurrentPlanFixture fixture, boolean connectedDedicated, boolean addonRoute) {
        this.fixture = fixture;
        this.connectedDedicated = connectedDedicated;
        this.addonRoute = addonRoute;
    }

    String checkpoint() {
        return " recurrence=" + caseIndex + " sort=" + sort;
    }

    int sort() {
        return sort;
    }

    String caseName() {
        return RecurrentPlanFixture.CASES.get(caseIndex);
    }

    boolean reconnectRequested() {
        return reconnectRequested;
    }

    void reconnected() {
        reconnectRequested = false;
        rejoined = true;
    }

    boolean captured() {
        return captured;
    }

    boolean usesWireless() {
        return addonRoute && !visited;
    }

    void wirelessOpened() {
        wirelessOpened = true;
    }

    Route route(RecurrentPlanControl.State state, String epoch, UUID player, String role) {
        if (!state.ready()
                || !state.epoch().equals(epoch)
                || player == null
                || !state.player().equals(player.toString())
                || !state.turn().equals(role)) return Route.WAIT;
        if (!visited && state.phase().equals("grid")) {
            visited = true;
            return Route.VISIT_GRID;
        }
        return Route.CONTINUE;
    }

    Step plan(
            Minecraft minecraft,
            UiSnapshot snapshot,
            Map<String, Boolean> checks,
            Consumer<String> screenshot,
            BiConsumer<Integer, Integer> moveMouse,
            BooleanSupplier validate) {
        if (!(minecraft.screen instanceof CraftConfirmScreen screen)) return Step.WAIT;
        if (usesWireless() && !wirelessOpened) return Step.WAIT;
        if (!RecurrentPlanObservation.verify(screen.getMenu())) return Step.WAIT;
        if (screen.getMenu().getPlan() == null) return Step.WAIT;
        if (screen.getMenu().getPlan().getEntries().stream()
                        .anyMatch(
                                value ->
                                        ((com.ctux.ae2craftingtime.mc1201.RecurrentPlanEntry) value)
                                                .ae2craftingtime$storedVariant())
                || snapshot.rows().stream()
                        .anyMatch(
                                value ->
                                        value.description().stream()
                                                .anyMatch(
                                                        text ->
                                                                text.key()
                                                                        .equals(
                                                                                "text.ae2craftingtime.plan.stored_variant"))))
            return Step.WAIT;
        mark(checks, "variant-clear", true);
        if (!connectedDedicated) {
            if (!serverVerified) {
                if (!validate.getAsBoolean()) return Step.WAIT;
                serverVerified = true;
            }
            if (!fixture.clientReady(screen.getMenu())) return Step.WAIT;
        }
        var row =
                snapshot.rows().stream()
                        .filter(
                                value ->
                                        value.description().stream()
                                                .anyMatch(
                                                        text ->
                                                                text.key()
                                                                        .equals(
                                                                                "text.ae2craftingtime.plan.recurrent")))
                        .findFirst()
                        .orElseGet(() -> snapshot.rows().stream().findFirst().orElse(null));
        if (row == null) return Step.WAIT;
        var label =
                row.description().stream()
                        .filter(text -> text.key().equals("text.ae2craftingtime.plan.recurrent"))
                        .findFirst()
                        .orElse(null);
        if (!connectedDedicated
                && fixture.recurrent()
                && label == null
                && !caseName().equals("large")) return Step.WAIT;
        if (snapshot.text().stream()
                .filter(text -> text.key().equals("text.ae2craftingtime.plan.recurrent"))
                .anyMatch(
                        text ->
                                text.bounds() == null
                                        || snapshot.rows().stream()
                                                .noneMatch(
                                                        value ->
                                                                text.bounds()
                                                                        .inside(value.cell()))))
            throw new IllegalStateException("Recurrent text escapes its native table cell");
        if (connectedDedicated && RecurrentPlanControl.state().recurrent() != (label != null))
            return Step.WAIT;
        if (connectedDedicated
                && label != null
                && !label.arguments()
                        .equals(List.of(Long.toString(RecurrentCampaign.REQUESTED_AMOUNT))))
            return Step.WAIT;
        checkLabel(label);
        if (label != null
                && snapshot.text().stream()
                        .filter(text -> text.key().equals("text.ae2craftingtime.plan.recurrent"))
                        .noneMatch(
                                text ->
                                        !text.bold()
                                                && java.util.Objects.equals(text.color(), 0xFF5555)
                                                && text.bounds() != null
                                                && recurrentBadgeMatches(
                                                        snapshot.badges(),
                                                        text.bounds(),
                                                        com.ctux.ae2craftingtime.mc1201
                                                                .ClientOptionsRuntime.current()
                                                                .badgeBackground())))
            throw new IllegalStateException("Recurrent label or badge differs from client options");
        if (!connectedDedicated
                && fixture.reported()
                && label != null
                && !label.arguments().equals(List.of(Long.toString(fixture.requestedAmount()))))
            throw new IllegalStateException(
                    "Recurrence label lost requested quantity " + fixture.requestedAmount());
        if (!row.cell().inside(snapshot.gui()))
            throw new IllegalStateException("Recurrence row escapes plan layout");
        mark(checks, "recurrent-row", true);
        mark(checks, "red-warning-style", true);
        mark(
                checks,
                "unchanged-quantity",
                label == null
                        || label.arguments().size() == 1
                                && label.rendered().endsWith(label.arguments().get(0)));
        mark(checks, "layout", row.cell().inside(snapshot.gui()));
        if (!connectedDedicated && sort++ < 3) {
            screenshot.accept("recurrent-" + caseName() + "-sort-" + sort + ".png");
            AbstractWidget button =
                    minecraft.screen.children().stream()
                            .filter(TtcSortButton.class::isInstance)
                            .map(TtcSortButton.class::cast)
                            .findFirst()
                            .orElseThrow();
            DriverPlatform.click(minecraft, button.getX() + 4, button.getY() + 4);
            return Step.SORTED;
        }
        hover = label != null;
        moveMouse.accept(
                row.cell().x() + row.cell().width() / 2, row.cell().y() + row.cell().height() / 2);

        return Step.HOVER;
    }

    static void checkLabel(UiSnapshot.ObservedText label) {
        if (label != null
                && (label.bold()
                        || !java.util.Objects.equals(label.color(), 0xFF5555)
                        || label.arguments().size() != 1
                        || !label.rendered().endsWith(label.arguments().get(0))))
            throw new IllegalStateException(
                    "Recurrence label lost its red warning style or amount");
    }

    Step tooltip(
            Minecraft minecraft,
            UiSnapshot snapshot,
            Map<String, Boolean> checks,
            Consumer<String> screenshot) {
        if (snapshot.tooltip().stream()
                .anyMatch(
                        text -> text.key().startsWith("text.ae2craftingtime.plan.stored_variant")))
            return Step.WAIT;
        var recurrent =
                snapshot.tooltip().stream()
                        .anyMatch(
                                text ->
                                        text.key()
                                                .equals(
                                                        "text.ae2craftingtime.plan.recurrent_hint"));
        if (hover != recurrent) return Step.WAIT;
        if (hover
                && snapshot.tooltip().stream()
                        .noneMatch(
                                text ->
                                        text.key().equals("text.ae2craftingtime.plan.recurrent")
                                                && !text.bold()
                                                && java.util.Objects.equals(
                                                        text.color(), 0xFF5555))) return Step.WAIT;

        if (connectedDedicated) return connectedTooltip(minecraft, checks, screenshot);
        mark(checks, "recurrent-tooltip", true);
        screenshot.accept("recurrent-" + caseName() + "-tooltip.png");
        if (caseIndex + 1 < RecurrentPlanFixture.CASES.size()
                && (!RecurrentPlanFixture.CASES.get(caseIndex + 1).equals("large")
                        || DriverPlatform.TARGET.equals("1.21.1-neoforge"))) {
            caseIndex++;
            serverVerified = false;
            sort = 0;
            minecraft.player.closeContainer();

            return Step.NEXT_CASE;
        }
        screenshot.accept("recurrent-plan-tooltip.png");
        return Step.CLOSE;
    }

    private Step connectedTooltip(
            Minecraft minecraft, Map<String, Boolean> checks, Consumer<String> screenshot) {
        var action =
                captured
                        ? "captured"
                        : rejoined
                                ? "rejoined"
                                : swapped ? "swapped" : visited ? "grid" : "initial";
        var observedMenu = ((CraftConfirmScreen) minecraft.screen).getMenu();
        if (!action.equals(capturedAction)) {
            screenshot.accept("recurrent-connected-" + action + ".png");
            System.out.println(
                    "AE2CT recurrence-frame action="
                            + action
                            + " player="
                            + minecraft.player.getUUID()
                            + " menu="
                            + observedMenu.containerId
                            + " revision="
                            + ((com.ctux.ae2craftingtime.mc1201.RecurrentPlanMenu) observedMenu)
                                    .ae2craftingtime$summaryRevision()
                            + " screenshot=recurrent-connected-"
                            + action
                            + ".png");
            capturedAction = action;
        }
        if (!RecurrentPlanControl.request(
                action,
                minecraft.player.getUUID(),
                observedMenu.containerId,
                ((com.ctux.ae2craftingtime.mc1201.RecurrentPlanMenu) observedMenu)
                        .ae2craftingtime$summaryRevision())) return Step.WAIT;
        var state = RecurrentPlanControl.state();
        if (!visited) return Step.WAIT;
        if (!swapped) {
            if (!state.phase().equals("swap")) return Step.WAIT;
            swapped = true;
            observedMenu.replan();
            return Step.REPLAN;
        }
        if (!rejoined) {
            if (!state.phase().equals("reconnect")) return Step.WAIT;
            reconnectRequested = true;
            return Step.WAIT;
        }
        if (!state.phase().equals("complete")) return Step.WAIT;
        if (!captured) {
            screenshot.accept("recurrent-plan-tooltip.png");
            captured = true;
            return Step.WAIT;
        }

        mark(checks, "recurrent-tooltip", true);
        return Step.DONE;
    }
}
