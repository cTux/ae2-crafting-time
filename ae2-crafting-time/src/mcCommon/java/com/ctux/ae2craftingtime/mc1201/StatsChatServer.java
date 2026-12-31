package com.ctux.ae2craftingtime.mc1201;

import com.ctux.ae2craftingtime.core.PlayerMessageRateLimit;
import com.ctux.ae2craftingtime.core.ProfileStats;
import com.ctux.ae2craftingtime.core.StatsChatAction;
import com.ctux.ae2craftingtime.core.ThroughputNumbers;
import com.ctux.ae2craftingtime.core.TimeEstimate;
import com.ctux.ae2craftingtime.core.TtcAccuracyStats;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class StatsChatServer {
    private static final PlayerMessageRateLimit RATE_LIMIT = new PlayerMessageRateLimit();

    public static void clear(UUID playerId) {
        RATE_LIMIT.clear(playerId);
    }

    public static void clear() {
        RATE_LIMIT.clear();
    }

    public static void handle(
            ServerPlayer player, String outputId, long amount, StatsChatAction action) {
        if (CoreMenuAccess.current(player) == null
                || !RATE_LIMIT.allow(player.getUUID(), System.currentTimeMillis())) {
            return;
        }
        if (action == StatsChatAction.RESET) {
            if (CoreTimeCommands.reset(player, outputId)
                    && ServerOptionsRuntime.enabled(
                            com.ctux.ae2craftingtime.core.OptionFeature.SHOW_CHAT_MESSAGES)) {
                notifyReset(
                        player,
                        Component.translatable("text.ae2craftingtime.chat.reset", outputId));
            }
            return;
        }
        if (amount <= 0
                || !ServerOptionsRuntime.enabled(
                        com.ctux.ae2craftingtime.core.OptionFeature.SHOW_CHAT_MESSAGES)) {
            return;
        }
        var details = CoreTimeCommands.details(player, outputId);
        if (details.isEmpty()) {
            broadcast(
                    player,
                    Component.translatable("text.ae2craftingtime.chat.no_cached", outputId));
            return;
        }
        var summary = summary(outputId, amount, details.get().stats());
        details.get()
                .accuracy()
                .ifPresent(
                        accuracy ->
                                summary.append(Component.literal(" | "))
                                        .append(accuracy(accuracy))
                                        .append(Component.literal("; "))
                                        .append(latestAccuracy(accuracy)));
        broadcast(player, summary);
    }

    static net.minecraft.network.chat.MutableComponent summary(
            String outputId, long amount, ProfileStats stats) {
        return Component.translatable(
                        "text.ae2craftingtime.chat.summary",
                        outputId,
                        amount,
                        TimeEstimate.milliseconds(amount, stats)
                                .<Component>map(TtcComponents::semanticEstimate)
                                .orElseGet(() -> Component.literal("?")))
                .append(Component.literal(" | "))
                .append(details(stats));
    }

    static Component details(ProfileStats stats) {
        var average = stats.averageTicksPerUnit();
        var latest = stats.latestTicksPerUnit();
        var unit =
                Component.translatable(
                        stats.unit() == com.ctux.ae2craftingtime.core.ProfileUnit.ITEM
                                ? "text.ae2craftingtime.unit.item.singular"
                                : stats.unit().translationKey());
        var component =
                average.isPresent() && latest.isPresent()
                        ? Component.translatableWithFallback(
                                "text.ae2craftingtime.chat.details.ms",
                                "%s observations · average: 1 %s / %sms · latest: 1 %s / %sms · %s %s/s",
                                stats.sampleCount(),
                                unit,
                                TimeEstimate.formatSampleTicks(average.getAsDouble()).orElse("?"),
                                unit,
                                TimeEstimate.formatSampleTicks(latest.getAsDouble()).orElse("?"),
                                ThroughputNumbers.full(stats.amountPerSecond()),
                                Component.translatable(stats.unit().translationKey()))
                        : Component.translatableWithFallback(
                                "text.ae2craftingtime.chat.details.rate.ms",
                                "%s observations · %s %s/ms · %s %s/s",
                                stats.sampleCount(),
                                ThroughputNumbers.full(stats.amountPerMillisecond()),
                                Component.translatable(stats.unit().translationKey()),
                                ThroughputNumbers.full(stats.amountPerSecond()),
                                Component.translatable(stats.unit().translationKey()));
        if (stats.usedSampleCount() != stats.sampleCount()) {
            component.append(
                    Component.translatable(
                            "text.ae2craftingtime.chat.details.used",
                            stats.usedSampleCount(),
                            stats.sampleCount()));
        }
        if (!stats.reliableEstimate()) {
            component.append(
                    Component.translatable("text.ae2craftingtime.chat.details.low_confidence"));
        }
        return component;
    }

    private static Component accuracy(TtcAccuracyStats stats) {
        if (stats.fullyCoveredSampleCount() == 0) {
            return Component.translatable(
                    "text.ae2craftingtime.value.accuracy_pending",
                    stats.sampleCount(),
                    percent(stats.averageCoverage()));
        }
        return Component.translatable(
                "text.ae2craftingtime.value.accuracy",
                stats.fullyCoveredSampleCount(),
                stats.sampleCount(),
                decimal(stats.meanAbsolutePercentageError()),
                decimal(stats.meanActualToPredictedRatio()),
                TimeEstimate.formatSignedSeconds(stats.meanSignedErrorSeconds()),
                percent(stats.averageCoverage()));
    }

    private static Component latestAccuracy(TtcAccuracyStats stats) {
        return Component.translatable(
                "text.ae2craftingtime.value.latest_accuracy",
                TimeEstimate.formatDuration(stats.lastPredictedSeconds() * 1000),
                TimeEstimate.formatDuration(stats.lastActualWallSeconds() * 1000),
                TimeEstimate.formatDuration(stats.lastActualTickSeconds() * 1000),
                stats.lastKnownRows(),
                stats.lastTotalRows());
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String percent(double ratio) {
        return decimal(ratio * 100.0);
    }

    private static void broadcast(ServerPlayer player, Component message) {
        var server = player.level().getServer();
        var chatType = ChatType.bind(ChatType.CHAT, player);
        for (var recipient : server.getPlayerList().getPlayers()) {
            recipient.connection.sendDisguisedChatMessage(message, chatType);
        }
    }

    private static void notifyReset(ServerPlayer player, Component message) {
        player.sendSystemMessage(message);
    }

    private StatsChatServer() {}
}
