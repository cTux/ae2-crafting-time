package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.CraftingBlockReason;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.core.StallDiagnostic;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.MinecraftServer;

/** Server-owned incident observation, independent of notification delivery. */
public final class CoreIssueObservation {
    public record Snapshot(Map<ProfileKey, StallDiagnostic> delayed,
            Map<ProfileKey, CraftingBlockReason> reasons, Set<ProfileKey> noSpace) { }

    public static void tick(Object scope, IGrid grid, Object logic, long tick, MinecraftServer server) {
        if (scope == null || server == null) return;
        if (!ProfilerBridge.trackingEnabled(scope) || ProfilerBridge.isSuspended(scope)) {
            ProfilerBridge.discardDisabledScope(scope, tick, server);
            IssueService.finish(scope);
            CorePresentationSink.tick(scope, grid, logic, tick, server,
                    new Snapshot(Map.of(), Map.of(), Set.of()));
            return;
        }
        var delayed = ProfilerBridge.delayedDiagnostics(scope, tick);
        var reasons = ProfilerBridge.liveBlockReasons(scope, grid, tick);
        var noSpace = CoreSpaceProbe.spaceKeys(grid, logic);
        IssueService.observe(scope, grid, delayed.keySet(), reasons, noSpace);
        CorePresentationSink.tick(scope, grid, logic, tick, server,
                new Snapshot(Map.copyOf(delayed), Map.copyOf(reasons), Set.copyOf(noSpace)));
    }

    private CoreIssueObservation() { }
}
