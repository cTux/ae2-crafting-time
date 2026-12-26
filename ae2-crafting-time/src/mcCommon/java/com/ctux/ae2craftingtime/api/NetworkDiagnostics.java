package com.ctux.ae2craftingtime.api;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingProvider;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.mc1201.*;
import com.ctux.ae2craftingtime.mc1201.net.ProviderHighlightS2C;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Server thread only. The open menu owns access checks and resolves the original grid. */
public final class NetworkDiagnostics {
    public interface Monitor {
        IGrid authorizedGrid(ServerPlayer viewer);
    }

    public record Row(UUID id, String output, String name, String reason, long tick, boolean active, boolean located) {}
    public record Page(int index, int total, List<Row> rows) {}

    private static IGrid current(ServerPlayer viewer) {
        if (!ServerOptionsRuntime.enabled(OptionFeature.ISSUE_HISTORY)
                || !(viewer.containerMenu instanceof Monitor monitor)) return null;
        return monitor.authorizedGrid(viewer);
    }

    public static Page page(ServerPlayer viewer, IssueHistory.Filter filter, int page) {
        var grid = current(viewer);
        if (grid == null) return new Page(0, 0, List.of());
        return map(IssueService.history(grid).page(filter, page));
    }

    public static Page window(ServerPlayer viewer, IssueHistory.Filter filter, int offset) {
        var grid = current(viewer);
        if (grid == null) return new Page(0, 0, List.of());
        return map(IssueService.history(grid).window(filter, offset));
    }

    private static Page map(IssueHistory.Page result) {
        return new Page(result.index(), result.total(), result.rows().stream().map(e ->
                new Row(e.id(), e.fault().output(), e.detail().name(), e.fault().reason(),
                        e.tick(), e.active(), !e.detail().positions().isEmpty())).toList());
    }

    public static boolean highlight(ServerPlayer viewer, UUID id) {
        var grid = current(viewer);
        if (grid == null) return false;
        var level = (ServerLevel) viewer.level();
        return IssueService.history(grid).locate(viewer, id, ProfilerBridge.dimensionId(level),
                pos -> isProvider(level, BlockPos.of(pos), grid),
                (recipient, target) -> StatsNetwork.sendTo(recipient, new ProviderHighlightS2C(
                        ProfilerBridge.networkId(grid), target.dimension(),
                        target.positions().stream().map(BlockPos::of).toList(), target.output(),
                        ProviderLocateCommand.HIGHLIGHT_SECONDS, false, null, true)));
    }

    private static boolean isProvider(ServerLevel level, BlockPos pos, IGrid grid) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof IInWorldGridNodeHost host)) return false;
        for (var side : Direction.values()) {
            var node = host.getGridNode(side);
            if (node != null && node.getGrid() == grid && node.getService(ICraftingProvider.class) != null) return true;
        }
        return false;
    }

    private NetworkDiagnostics() {}
}
