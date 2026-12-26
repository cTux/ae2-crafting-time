package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEItemKey;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.oktawia.crazyae2addons.entities.CrazyPatternProviderBE;

/** Execute the real processing pattern through Crazy AE2's provider entity. */
final class CoreCrazyProviderFixture implements CoreAddonFixture {
    private boolean placed;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = player.serverLevel();
        var pos = terminal.east(4);
        if (!placed) {
            CoreDriverPlatform.placeQualified(player, pos, "crazyae2addons:crazy_pattern_provider");
            placed = true;
            return false;
        }
        if (!(level.getBlockEntity(pos) instanceof CrazyPatternProviderBE provider))
            throw new IllegalStateException("Crazy AE2 provider did not replace native provider");
        var anchor = level.getBlockEntity(terminal);
        if (!(anchor instanceof IInWorldGridNodeHost host)) return false;
        var anchorNode = Arrays.stream(Direction.values()).map(host::getGridNode)
                .filter(Objects::nonNull).findFirst().orElse(null);
        var providerNode = provider.getMainNode().getNode();
        if (anchorNode == null || providerNode == null) return false;
        if (providerNode.getGrid() != grid) GridHelper.createConnection(anchorNode, providerNode);
        if (!provider.getMainNode().isActive() || providerNode.getGrid() != grid) return false;
        CoreDriverPlatform.pattern(provider);
        return grid.getCraftingService().getCraftingFor(AEItemKey.of(Items.SMOOTH_STONE)).size() == 1;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public String owner() { return "crazyae2addons/crazy-pattern-provider"; }
}
