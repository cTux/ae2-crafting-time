package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEKey;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.ProfileStats;
import com.ctux.ae2craftingtime.core.TtcEstimate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Server-thread, current-menu read boundary for future split consumers. */
public final class CoreReadApi {
    public record Incident(UUID id, long tick, String outputId, String reason, boolean active) { }

    /** Empty means unavailable or unauthorized, never zero duration. Amounts use AEKey units. */
    public static Optional<ProfileStats> stats(ServerPlayer viewer, IGrid grid, AEKey key) {
        if (!authorized(viewer, grid) || key == null) return Optional.empty();
        return ProfilerBridge.stats(ProfilerBridge.key(ProfilerBridge.networkId(grid), key));
    }

    /** Empty means the CPU has no trustworthy estimate or the viewer lost context. */
    public static Optional<TtcEstimate> remaining(ServerPlayer viewer, IGrid grid, ICraftingCPU cpu) {
        var context = CoreMenuAccess.current(viewer);
        if (context == null || context.grid() != grid || cpu == null || context.cpu() != cpu
                || !grid.getCraftingService().getCpus().contains(cpu))
            return Optional.empty();
        var estimate = ProfilerBridge.remainingJobEstimate(cpu, grid, viewer.level().getGameTime());
        com.ctux.ae2craftingtime.core.DebugHub.emit(
                com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER, () ->
                com.ctux.ae2craftingtime.core.DebugEvent.of(
                        com.ctux.ae2craftingtime.core.DebugEvent.Side.SERVER,
                        com.ctux.ae2craftingtime.core.DebugEvent.Module.CORE,
                        com.ctux.ae2craftingtime.core.DebugEvent.Kind.ESTIMATE,
                        com.ctux.ae2craftingtime.core.DebugHub.job(cpu), null,
                        estimate.isPresent() ? com.ctux.ae2craftingtime.core.DebugEvent.Outcome.AVAILABLE :
                                com.ctux.ae2craftingtime.core.DebugEvent.Outcome.MISSING));
        return estimate;
    }

    /** At most ten immutable entries from the current authorized grid. */
    public static List<Incident> incidents(ServerPlayer viewer, IGrid grid, int page) {
        if (!authorized(viewer, grid)) return List.of();
        return IssueService.history(grid).page(IssueHistory.Filter.ALL, page).rows().stream()
                .map(entry -> new Incident(entry.id(), entry.tick(), entry.fault().output(),
                        entry.fault().reason(), entry.active())).toList();
    }

    private static boolean authorized(ServerPlayer viewer, IGrid grid) {
        var context = CoreMenuAccess.current(viewer);
        return context != null && context.grid() == grid;
    }

    private CoreReadApi() { }
}
