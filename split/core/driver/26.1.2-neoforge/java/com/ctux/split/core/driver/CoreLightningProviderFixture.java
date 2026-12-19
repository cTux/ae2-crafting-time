package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import com.moakiee.ae2lt.blockentity.OverloadedPatternProviderBlockEntity;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The 26.1.2 Lightning Tech integration owns a provider, not a time-wheel CPU. */
final class CoreLightningProviderFixture implements CoreAddonFixture {
    private boolean placed;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        var position = terminal.east(4);
        if (!placed) {
            if (!(level.getBlockEntity(position) instanceof PatternProviderBlockEntity provider))
                throw new IllegalStateException("Native provider disappeared before Lightning Tech replacement");
            var pattern = provider.getLogic().getPatternInv().getStackInSlot(0).copy();
            provider.getLogic().getPatternInv().setItemDirect(0, ItemStack.EMPTY);
            CoreDriverPlatform.placeQualified(player, position, "ae2lt:overloaded_pattern_provider");
            if (!(level.getBlockEntity(position) instanceof OverloadedPatternProviderBlockEntity replacement))
                throw new IllegalStateException("Lightning Tech overloaded provider was not placed");
            replacement.getExposedPatternInventory().setItemDirect(0, pattern);
            placed = true;
            return false;
        }
        if (!(level.getBlockEntity(position) instanceof OverloadedPatternProviderBlockEntity provider)) return false;
        if (!provider.getMainNode().isReady()) return false;
        if (!(level.getBlockEntity(terminal.east(3)) instanceof IInWorldGridNodeHost anchor))
            throw new IllegalStateException("Lightning Tech provider anchor disappeared");
        var anchorNode = Arrays.stream(Direction.values()).map(anchor::getGridNode).filter(Objects::nonNull)
                .filter(node -> node.getGrid() == grid).findFirst().orElse(null);
        var providerNode = provider.getMainNode().getNode();
        if (anchorNode == null || providerNode == null) return false;
        if (providerNode.getGrid() != grid) GridHelper.createConnection(anchorNode, providerNode);
        provider.getLogic().updatePatterns();
        return provider.getMainNode().isActive() && providerNode.getGrid() == grid &&
                grid.getCraftingService().isCraftable(appeng.api.stacks.AEItemKey.of(
                        net.minecraft.world.item.Items.SMOOTH_STONE));
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (!placed) throw new IllegalStateException("Lightning Tech provider was not installed");
    }

    @Override public String owner() { return "ae2lt/overloaded-provider"; }
}
