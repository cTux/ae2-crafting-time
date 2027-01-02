package com.ctux.split.core.internal;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.util.AEPartLocation;
import appeng.helpers.DualityInterface;
import appeng.helpers.IInterfaceHost;
import appeng.me.cache.CraftingGridCache;
import appeng.tile.misc.InterfaceTileEntity;
import com.ctux.ae2craftingtime.core.IssueHistory;
import com.ctux.ae2craftingtime.core.OptionFeature;
import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.backport.core.Settings;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.world.level.block.entity.BlockEntity;

final class ProviderCheck {
    private ProviderCheck() {}

    static void poll(
            IssueHistory history,
            Object cpu,
            ProfileKey key,
            long tick,
            IGrid grid,
            Collection<ICraftingPatternDetails> patterns) {
        IEnergyGrid energy = grid.getCache(IEnergyGrid.class);
        ICraftingGrid crafting = grid.getCache(ICraftingGrid.class);
        String reason = energy.isNetworkPowered() ? "DELAYED" : "NO_POWER";
        String output = key.outputId();
        List<Long> positions = new ArrayList<>();
        String dimension = "";
        if (crafting instanceof CraftingGridCache cache) {
            for (var pattern : patterns) {
                var mediums = cache.getMediums(pattern);
                if (!pattern.getOutputs().isEmpty())
                    output = Registry.ITEM.getKey(pattern.getOutputs().get(0).getItem()).toString();
                if (mediums.isEmpty() && reason.equals("DELAYED")) reason = "NO_PROVIDER";
                for (var medium : mediums) {
                    BlockEntity tile =
                            medium instanceof IInterfaceHost host
                                    ? host.getTileEntity()
                                    : medium instanceof DualityInterface dual
                                            ? dual.getTile()
                                            : null;
                    if (tile == null || tile.getLevel() == null) continue;
                    String world = tile.getLevel().dimension().location().toString();
                    if (!positions.isEmpty() && !dimension.equals(world)) continue;
                    dimension = world;
                    positions.add(tile.getBlockPos().asLong());
                    if (tile instanceof InterfaceTileEntity provider && reason.equals("DELAYED")) {
                        var node = provider.getGridNode(AEPartLocation.INTERNAL);
                        if (node != null && !node.meetsChannelRequirements()) reason = "NO_CHANNEL";
                        else if (medium.isBusy()) reason = "INPUT_BLOCKED";
                        else if (provider.getTargets().stream()
                                .noneMatch(
                                        dir -> {
                                            var pos = tile.getBlockPos().relative(dir);
                                            return tile.getLevel().hasChunkAt(pos)
                                                    && tile.getLevel().getBlockEntity(pos) != null;
                                        })) reason = "NO_TARGET";
                    }
                    if (positions.size() >= 16) break;
                }
                break;
            }
        }
        OptionFeature detection =
                switch (reason) {
                    case "NO_CHANNEL" -> OptionFeature.NO_CHANNEL_DETECTION;
                    case "NO_PROVIDER" -> OptionFeature.NO_PROVIDER_DETECTION;
                    case "NO_TARGET" -> OptionFeature.NO_TARGET_DETECTION;
                    case "NO_POWER" -> OptionFeature.NO_POWER_DETECTION;
                    case "INPUT_BLOCKED" -> OptionFeature.INPUT_BLOCKED_DETECTION;
                    default -> OptionFeature.DELAYED_DETECTION;
                };
        if (!Settings.enabled(detection)) reason = "DELAYED";
        var detail = new IssueHistory.Detail(output, dimension, positions);
        history.poll(cpu, tick, List.of(new IssueHistory.Fault(output, reason)), ignored -> detail);
    }
}
