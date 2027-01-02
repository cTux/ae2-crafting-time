package com.ctux.ae2craftingtime.api;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.util.AEPartLocation;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import com.ctux.backport.core.Settings;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Server thread only. The open menu owns access checks and resolves the original grid. */
public final class NetworkDiagnostics {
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

    private static IGrid current(ServerPlayer viewer) {
        if (!Settings.enabled(OptionFeature.ISSUE_HISTORY)
                || !(viewer.containerMenu instanceof Monitor monitor)) return null;
        return monitor.authorizedGrid(viewer);
    }

    public static Page page(ServerPlayer viewer, IssueHistory.Filter filter, int page) {
        var grid = current(viewer);
        if (grid == null) return new Page(0, 0, List.of());
        return map(
                NetworkHistory.of(grid)
                        .incidents
                        .history(NetworkHistory.network(grid))
                        .page(filter, page));
    }

    public static Page window(ServerPlayer viewer, IssueHistory.Filter filter, int offset) {
        var grid = current(viewer);
        if (grid == null) return new Page(0, 0, List.of());
        return map(
                NetworkHistory.of(grid)
                        .incidents
                        .history(NetworkHistory.network(grid))
                        .window(filter, offset));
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

    public static boolean highlight(ServerPlayer viewer, UUID id) {
        var grid = current(viewer);
        if (grid == null) return false;
        var level = (ServerLevel) viewer.level;
        return NetworkHistory.of(grid)
                .incidents
                .history(NetworkHistory.network(grid))
                .locate(
                        viewer,
                        id,
                        level.dimension().location().toString(),
                        packed -> {
                            BlockPos target = BlockPos.of(packed);
                            if (!level.hasChunkAt(target)
                                    || !(level.getBlockEntity(target) instanceof IGridHost host))
                                return false;
                            if (!(host instanceof ICraftingProvider)) return false;
                            var node = host.getGridNode(AEPartLocation.INTERNAL);
                            return node != null && node.getGrid() == grid;
                        },
                        (recipient, target) -> {
                            for (long packed : target.positions()) {
                                BlockPos p = BlockPos.of(packed);
                                level.sendParticles(
                                        recipient,
                                        ParticleTypes.END_ROD,
                                        true,
                                        p.getX() + 0.5,
                                        p.getY() + 0.6,
                                        p.getZ() + 0.5,
                                        32,
                                        0.45,
                                        0.45,
                                        0.45,
                                        0.01);
                                recipient.displayClientMessage(
                                        new TextComponent(
                                                p.getX() + ", " + p.getY() + ", " + p.getZ()),
                                        true);
                            }
                        });
    }

    private NetworkDiagnostics() {}
}
