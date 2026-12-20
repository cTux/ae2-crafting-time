package com.ctux.ae2craftingtime.mc1201;

import java.util.Optional;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import com.ctux.ae2craftingtime.core.CraftingBlockReason;
import com.ctux.ae2craftingtime.core.PlayerRequestRateLimit;
import com.ctux.ae2craftingtime.core.RowStatsCollection;
import com.ctux.ae2craftingtime.core.RowStatsRequestId;
import com.ctux.ae2craftingtime.core.StatsEntry;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

public final class StatsRequestHandler {
    private static final PlayerRequestRateLimit RATE_LIMIT = new PlayerRequestRateLimit();

    private StatsRequestHandler() {
    }

    public static Response collect(ServerPlayer player, List<String> keys, RowStatsRequestId requestId) {
        keys = com.ctux.ae2craftingtime.core.PacketLimits.checkedKeys(keys);
        if (!StatsNetwork.canSend(player)
                || !requestId.matchesContext(StatsRequestContext.cpuContext(player.containerMenu))
                || !RATE_LIMIT.allow(player.getUUID(), keys.size(), java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()))) {
            return null;
        }
        var context = StatsRequestContext.current(player);
        if (context.grid() == null) return null;
        if (!requestId.matchesJob(StatsRequestContext.currentJobId(context.craftingCpu()))) return null;
        var rows = CoreTimeQueries.rows(player, context.grid(), context.craftingCpu(), keys,
                RowStatsCollection.needsInventory(player.containerMenu.getClass().getName())).orElse(null);
        if (rows == null) return null;
        var gameTick = player.level().getGameTime();
        if (shouldNotify(context.craftingCpu(), rows)) {
            // Backup path: tick notifications already cover closed screens, but a status
            // request must never duplicate them and must only notify the job owner.
            DelayedNotificationServer.maybeNotify(context.craftingCpu(), context.grid(), gameTick,
                    player.level().getServer());
            BlockReasonNotifier.maybeNotifyPower(context.craftingCpu(), context.grid(), gameTick,
                    player.level().getServer());
        }
        return new Response(rows.entries(), rows.amounts(), rows.waiting(),
                rows.reasons(), rows.chance(), rows.remaining(),
                StatsRequestContext.cpuContext(player.containerMenu));
    }

    public static void clear() { RATE_LIMIT.clear(); }

    public static void clear(java.util.UUID playerId) { RATE_LIMIT.clear(playerId); }

    static boolean shouldNotify(Object selectedCpu, CoreTimeQueries.Rows rows) {
        return selectedCpu != null && rows.selectedCpuListed();
    }

    public record Response(List<StatsEntry> entries, Map<String, Long> networkAmounts,
            Map<String, Long> waitingTicks, Map<String, CraftingBlockReason> blockReasons,
            Map<String, Integer> chanceOutputs,
            Optional<TtcEstimate> totalTtcEstimate, long cpuContext) {
    }
}
