package com.ctux.split.core.internal;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingProvider;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.mc1201.legacy.core.mixin.GridStorageAccess;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Trusted server-side incident reads for the Monitor menu. No presentation transport lives in Core.
 */
public final class CoreMonitorDiagnostics {
    public interface Monitor {
        IGrid authorizedGrid(ServerPlayer viewer);
    }

    public record Row(
            UUID id,
            String output,
            String name,
            String reason,
            long tick,
            boolean active,
            boolean located) {}

    public record Page(int index, int total, List<Row> rows) {}

    public record Target(
            String networkId, String dimension, String output, List<BlockPos> positions) {}

    private CoreMonitorDiagnostics() {}

    private static IGrid current(ServerPlayer viewer) {
        if (viewer == null
                || viewer.level.getServer() == null
                || !viewer.level.getServer().isSameThread()
                || !(viewer.containerMenu instanceof Monitor monitor)) return null;
        return monitor.authorizedGrid(viewer);
    }

    public static Page page(ServerPlayer viewer, IssueHistory.Filter filter, int requested) {
        var grid = current(viewer);
        if (grid == null) return new Page(0, 0, List.of());
        return map(grid.getService(GridIssues.class).history().page(filter, requested));
    }

    public static Page window(ServerPlayer viewer, IssueHistory.Filter filter, int offset) {
        var grid = current(viewer);
        if (grid == null) return new Page(0, 0, List.of());
        return map(grid.getService(GridIssues.class).history().window(filter, offset));
    }

    private static Page map(IssueHistory.Page result) {
        return new Page(
                result.index(),
                result.total(),
                result.rows().stream()
                        .map(
                                e ->
                                        new Row(
                                                e.id(),
                                                e.fault().output(),
                                                e.detail().name(),
                                                e.fault().reason(),
                                                e.tick(),
                                                e.active(),
                                                !e.detail().positions().isEmpty()))
                        .toList());
    }

    public static Target locate(ServerPlayer viewer, UUID id) {
        var grid = current(viewer);
        if (grid == null) return null;
        var level = (ServerLevel) viewer.level;
        var result = new IssueHistory.Target[1];
        boolean located =
                grid.getService(GridIssues.class)
                        .history()
                        .locate(
                                viewer,
                                id,
                                level.dimension().location().toString(),
                                pos -> isProvider(level, BlockPos.of(pos), grid),
                                (recipient, target) -> result[0] = target);
        if (!located || result[0] == null) return null;
        return new Target(
                "ae2:" + ((GridStorageAccess) grid).craftingTimeStorage().getID(),
                result[0].dimension(),
                result[0].output(),
                result[0].positions().stream().map(BlockPos::of).toList());
    }

    private static boolean isProvider(ServerLevel level, BlockPos pos, IGrid grid) {
        if (!level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof IInWorldGridNodeHost host)) return false;
        for (var side : Direction.values()) {
            var node = host.getGridNode(side);
            if (node != null
                    && node.getGrid() == grid
                    && node.getService(ICraftingProvider.class) != null) return true;
        }
        return false;
    }
}
