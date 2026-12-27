package com.ctux.ae2craftingtime.mc1201;

import appeng.api.stacks.AEKey;
import com.ctux.ae2craftingtime.core.ClientConfig;
import com.ctux.ae2craftingtime.core.IntegrationRead;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.RequesterTtcLayout;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class RequesterTtc {
    private RequesterTtc() {}

    public interface Renderer {
        void draw(int x, int y, Component label, int color, float alignment, float scale, int padding);
    }

    public static void draw(java.util.List<Object> lines, int scroll, int rowAmount, int headerHeight,
            int rowHeight, Renderer renderer) {
        if (!ClientOptionsRuntime.enabled(OptionFeature.ME_REQUESTER)
                || !TimeIntegrationLog.available("merequester") || lines.isEmpty()) {
            return;
        }

        var estimates = new ArrayList<Estimate>();
        try {
            for (var row = 0; row < rowAmount && scroll + row < lines.size(); row++) {
                estimates.add(estimate(lines.get(scroll + row)));
            }
        } catch (IntegrationRead.Failure failure) {
            TimeIntegrationLog.disable("merequester", failure);
            return;
        }

        var knownSeconds = estimates.stream().flatMap(estimate -> estimate.seconds().stream())
                .mapToDouble(TtcEstimate::durationMs).toArray();
        var minSeconds = knownSeconds.length == 0 ? 0 : java.util.Arrays.stream(knownSeconds).min().orElseThrow();
        var maxSeconds = knownSeconds.length == 0 ? 0 : java.util.Arrays.stream(knownSeconds).max().orElseThrow();
        for (var row = 0; row < estimates.size(); row++) {
            var estimate = estimates.get(row);
            var color = estimate.seconds().isPresent()
                    ? ClientOptionsRuntime.ttcColor(estimate.seconds().get().durationMs(), minSeconds, maxSeconds)
                    : ClientOptionsRuntime.current().color(ClientConfig.Color.COLLECTING);
            var rowIndex = row;
            estimate.label().ifPresent(label -> {
                drawRowBadge(renderer, headerHeight, rowHeight, rowIndex, label, color);
                TimeIntegrationLog.observe("merequester", "row");
            });
        }

        TimeEstimate.total(estimates.stream().filter(estimate -> estimate.label().isPresent())
                .map(Estimate::seconds).toList())
                .ifPresent(eta -> {
                    renderer.draw(160, 6, TtcText.totalTtc(eta),
                            ClientOptionsRuntime.current().color(ClientConfig.Color.TOTAL),
                            0.5f, 0.5f, 2);
                    TimeIntegrationLog.observe("merequester", "total");
                });
    }

    private static void drawRowBadge(Renderer renderer, int headerHeight, int rowHeight, int row, Component label, int color) {
        var font = Minecraft.getInstance().font;
        var y = RequesterTtcLayout.rowTop(headerHeight, rowHeight, row);
        renderer.draw(RequesterTtcLayout.BADGE_X, y, label, color, 0.0f,
                RequesterTtcLayout.rowScale(font.width(label), font.lineHeight), 1);
    }

    private static Estimate estimate(Object request) {
        var key = getKey(request);
        var amount = getLong(request, "getAmount");
        if (key.isEmpty() || amount <= 0) {
            return Estimate.empty();
        }
        TimeIntegrationLog.observe("merequester", "request-read");

        var profileKey = ProfilerBridge.key(key.get());
        ClientStatsRequests.request(profileKey);
        var networkAmount = ClientStats.networkAmount(profileKey);
        if (!TimeEstimate.hasPendingAmount(amount, networkAmount)) {
            return Estimate.empty();
        }
        var stats = ClientStats.CACHE.get(profileKey);
        if (stats.isEmpty() || networkAmount.isEmpty()) {
            return new Estimate(Optional.of(TtcText.noStats()), Optional.empty());
        }

        var normalized = AeKeyAmounts.normalize(key.get(), amount - networkAmount.getAsLong());
        var seconds = TimeEstimate.milliseconds(normalized, stats.get());
        var label = Optional.of(seconds.<Component>map(TtcText::ttc).orElseGet(TtcText::noStats));
        return new Estimate(label, seconds);
    }

    private static Optional<AEKey> getKey(Object request) {
        return Optional.ofNullable(IntegrationRead.invoke(request, "getKey", AEKey.class));
    }

    private static long getLong(Object request, String methodName) {
        var value = IntegrationRead.invoke(request, methodName, Number.class);
        return value == null ? 0 : value.longValue();
    }

    private record Estimate(Optional<Component> label, Optional<TtcEstimate> seconds) {
        private static Estimate empty() {
            return new Estimate(Optional.empty(), Optional.empty());
        }
    }
}
