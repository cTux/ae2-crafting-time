package com.ctux.split.debug;

import com.ctux.ae2craftingtime.core.DebugEvent;
import com.ctux.ae2craftingtime.core.OptionFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Client observations owned by one writer. No screen, stack or player is retained. */
public final class CraftingTrail {
    public enum Screen { TERMINAL, AMOUNT, CONFIRMATION, STATUS, CPU, OTHER }
    public enum Action {
        SCREEN_OPENED, SCREEN_CLOSED, ITEM_SELECTED, AMOUNT_CONFIRMED,
        SUBMIT_REQUESTED, CANCEL_REQUESTED, PLAN_BACK, FEATURE_ENABLED
    }

    record Step(Action action, Screen screen, String item, int quantity, List<OptionFeature> features) {
        Step(Action action, Screen screen, String item, int quantity) {
            this(action, screen, item, quantity, List.of());
        }

        OptionFeature feature() {
            return features.isEmpty() ? null : features.get(features.size() - 1);
        }

        String description() {
            String text = action.name().toLowerCase(Locale.ROOT).replace('_', ' ');
            if (screen != null) text += " " + screen.name().toLowerCase(Locale.ROOT);
            if (item != null) text += " " + item;
            if (quantity > 0) text += " x" + quantity;
            for (var feature : features) text += " " + feature.key();
            return text;
        }
    }

    private final Consumer<Step> record;
    private final List<OptionFeature> enabled = new ArrayList<>();
    private Screen current;
    private String selected;

    CraftingTrail(Consumer<Step> record) {
        this.record = record;
    }

    public void change(Screen next) {
        if (current != null) record.accept(new Step(Action.SCREEN_CLOSED, current, null, 0));
        current = next;
        enabled.clear();
        if (next == Screen.AMOUNT) selected = null;
        if (next != null) record.accept(new Step(Action.SCREEN_OPENED, next, null, 0));
    }

    public void select(String resource) {
        String item = DebugEvent.safeResource(resource);
        if (item == null || item.equals(selected)) return;
        selected = item;
        record.accept(new Step(Action.ITEM_SELECTED, null, item, 0));
    }

    public void confirm(String item, int quantity) {
        select(item);
        record.accept(new Step(Action.AMOUNT_CONFIRMED, null, selected, Math.max(0, quantity)));
    }

    public void request(Action action) {
        record.accept(new Step(action, null, null, 0));
    }

    public void feature(OptionFeature feature) {
        if ((current == Screen.CONFIRMATION || current == Screen.STATUS || current == Screen.CPU)
                && !enabled.contains(feature)) {
            enabled.add(feature);
            record.accept(new Step(Action.FEATURE_ENABLED, current, null, 0, List.copyOf(enabled)));
        }
    }
}
