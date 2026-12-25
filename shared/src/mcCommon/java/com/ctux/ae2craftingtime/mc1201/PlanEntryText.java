package com.ctux.ae2craftingtime.mc1201;

import appeng.api.stacks.AmountFormat;
import appeng.menu.me.crafting.CraftingPlanSummaryEntry;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.OptionFeature;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import java.util.ArrayList;
import java.util.List;

/** Preserve the renderer's own lines before adding row estimates or tooltip details. */
public final class PlanEntryText {
    private PlanEntryText() {}

    public static List<Component> description(CraftingPlanSummaryEntry entry, List<Component> original) {
        var lines = new ArrayList<>(original);
        var before = lines.size();
        MutableComponent amounts = null;
        if (ClientOptionsRuntime.enabled(OptionFeature.COMPACT_STATUS_AMOUNTS)) {
            var key = entry.getWhat();
            long stored = entry.getStoredAmount(), craft = entry.getCraftAmount();
            amounts = PlanAmountLines.compact(lines, stored,
                    stored > 0 ? key.formatAmount(stored, AmountFormat.SLOT) : null,
                    craft, craft > 0 ? key.formatAmount(craft, AmountFormat.SLOT) : null);
        }
        if (showStoredVariant(entry)) {
            lines.add(RowTextColor.neutral(TtcText.storedVariant(), ClientOptionsRuntime.current()));
        }
        var beforeTtc = lines.size();
        appendTtc(entry, lines);
        if (amounts != null) {
            var status = lines.size() > beforeTtc ? lines.get(beforeTtc) : null;
            RowTextColor.amounts(amounts, status, ClientOptionsRuntime.current());
        }
        TimeIntegrationLog.growth("plan-row", before, lines.size());
        return lines;
    }

    public static List<Component> tooltip(CraftingPlanSummaryEntry entry, List<Component> original) {
        var lines = new ArrayList<>(original);
        if (ClientOptionsRuntime.enabled(OptionFeature.COMPACT_STATUS_AMOUNTS)
                && (entry.getStoredAmount() > 0 || entry.getCraftAmount() > 0)) {
            lines.add(TtcText.planAmountsLegend());
        }
        if (showStoredVariant(entry)) {
            lines.addAll(TtcText.storedVariantHints());
        }
        if (entry.getMissingAmount() > 0 && ((RecurrentPlanEntry) entry).ae2craftingtime$recurrent()
                && ClientOptionsRuntime.enabled(OptionFeature.RECURRENT_STATUS)
                && ClientOptionsRuntime.profilingEnabled()) {
            lines.add(TtcText.recurrentHint());
        }
        if (entry.getCraftAmount() <= 0) {
            return lines;
        }

        if (ClientOptionsRuntime.enabled(OptionFeature.DETAILED_TOOLTIPS)) {
            appendStatsTooltip(entry, lines);
        }
        if (ClientOptionsRuntime.enabled(OptionFeature.CONTROL_HINTS)) {
            if (ClientOptionsRuntime.enabled(OptionFeature.TTC_DETAILS_CLICK))
                lines.add(TtcText.detailsHint().withStyle(ChatFormatting.GRAY));
            if (ClientOptionsRuntime.enabled(OptionFeature.RESET_HISTORY_CLICK))
                lines.add(TtcText.resetHint().withStyle(ChatFormatting.GRAY));
        }
        TimeIntegrationLog.observe("ae2craftingtime", "plan-tooltip");
        return lines;
    }

    private static boolean showStoredVariant(CraftingPlanSummaryEntry entry) {
        return com.ctux.ae2craftingtime.core.PlanStoredVariantLifecycle.show(
                entry.getWhat() instanceof appeng.api.stacks.AEItemKey, entry.getMissingAmount(),
                ((RecurrentPlanEntry) entry).ae2craftingtime$storedVariant(),
                ClientOptionsRuntime.profilingEnabled());
    }

    private static void appendTtc(CraftingPlanSummaryEntry entry, List<Component> lines) {
        if (!ClientOptionsRuntime.enabled(OptionFeature.PLAN_ROWS) || entry.getCraftAmount() <= 0) {
            return;
        }

        var key = ProfilerBridge.key(entry.getWhat());
        ClientStatsRequests.request(key);
        ClientStats.CACHE.get(key).ifPresentOrElse(stats -> TimeEstimate
                .milliseconds(AeKeyAmounts.normalize(entry.getWhat(), entry.getCraftAmount()), stats)
                .ifPresentOrElse(eta -> lines.add(ttcLine(key, eta, entry.getMissingAmount() <= 0)),
                        () -> addCollecting(lines)),
                () -> addCollecting(lines));
    }

    private static void addCollecting(List<Component> lines) {
        if (ClientOptionsRuntime.enabled(OptionFeature.COLLECTING_STATUS))
            lines.add(RowTextColor.neutral(TtcText.ttcCollectingData(), ClientOptionsRuntime.current()));
    }

    private static void appendStatsTooltip(CraftingPlanSummaryEntry entry, List<Component> lines) {
        var key = ProfilerBridge.key(entry.getWhat());
        ClientStats.CACHE.get(key).ifPresentOrElse(stats -> {
            lines.addAll(TtcText.statsLines(stats));
        }, () -> ClientStatsRequests.request(key));
    }

    private static Component ttcLine(com.ctux.ae2craftingtime.core.ProfileKey key, com.ctux.ae2craftingtime.core.TtcEstimate eta,
            boolean allowInstant) {
        return RowTextColor.estimate(eta, TtcColorContext.get(key), ClientOptionsRuntime.current(), allowInstant);
    }
}
