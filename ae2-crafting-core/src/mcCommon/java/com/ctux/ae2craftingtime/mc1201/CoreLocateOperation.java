package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.PacketLimits;
import com.ctux.ae2craftingtime.core.ProfileKey;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Guarded server lookup; the presentation module owns messages and highlights. */
public final class CoreLocateOperation {
    public record Result(String networkId, String dimension, String outputId, List<BlockPos> positions) {
        public Result { positions = List.copyOf(positions); }
    }

    public static Result locate(ServerPlayer player, String outputId) {
        var context = CoreMenuAccess.current(player);
        if (context == null || context.cpu() == null) return null;
        return locate(player, outputId, context.grid(), context.cpu());
    }

    /** Legacy optional CPU adapters supply their selected scope; Core still checks the current grid. */
    public static Result locate(ServerPlayer player, String outputId, IGrid grid, Object scope) {
        var context = CoreMenuAccess.current(player);
        if (context == null || context.grid() != grid || scope == null || outputId == null
                || !grid.getCraftingService().getCpus().contains(scope)) return null;
        if (scope == context.cpu()) {
            if (!grid.getCraftingService().getCpus().contains(context.cpu())) return null;
        } else {
            var type = scope.getClass().getName();
            if (!ServerOptionsRuntime.scopeEnabled(scope) ||
                    !(type.startsWith("net.pedroksl.advanced_ae.") || type.startsWith("cn.dancingsnow.neoecoae.")
                            || type.startsWith("com.moakiee.ae2lt."))) return null;
        }
        ProfileKey unscoped;
        try { unscoped = new ProfileKey(outputId); }
        catch (IllegalArgumentException ignored) { return null; }
        var owner = ProfilerBridge.jobOwner(scope).orElse(null);
        if (owner == null || !owner.equals(player.getUUID())) return null;
        var scoped = new ProfileKey(ProfilerBridge.networkId(context.grid()), unscoped.outputId());
        var positions = ProfilerBridge.locatePositions(scope, grid, scoped).stream()
                .filter(pos -> ProviderBlockTargets.keepForHighlight(grid.getPivot().getLevel(), pos))
                .limit(PacketLimits.MAX_HIGHLIGHT_POSITIONS).toList();
        if (positions.isEmpty()) return null;
        var dimension = ProfilerBridge.dimensionId(context.grid());
        if (dimension.isBlank()) return null;
        return new Result(scoped.networkId(), dimension, unscoped.outputId(), positions);
    }

    private CoreLocateOperation() { }
}
