package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.block.crafting.PatternProviderBlock;
import appeng.block.crafting.PushDirection;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.core.definitions.AEBlocks;
import com.fish_dan_.data_energistics.blockentity.patternprovider.AdaptivePatternProviderBlockEntity;
import com.fish_dan_.data_energistics.registry.DEBlocks;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** Native CPU through Data Energistics' Adaptive Pattern Provider. */
final class CoreDataEnergisticsFixture implements CoreAddonFixture {
    private BlockPos providerPos;
    private boolean stocked;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (providerPos == null) {
            providerPos = terminal.east(12);
            for (int depth = 0; depth < 4; depth++)
                if (!level.isEmptyBlock(providerPos.below(depth)))
                    throw new IllegalStateException("Data Energistics provider area is occupied");
            level.setBlockAndUpdate(providerPos, DEBlocks.ADAPTIVE_PATTERN_PROVIDER.get().defaultBlockState()
                    .setValue(PatternProviderBlock.PUSH_DIRECTION, PushDirection.DOWN));
            level.setBlockAndUpdate(providerPos.below(), Blocks.FURNACE.defaultBlockState());
            level.setBlockAndUpdate(providerPos.below(2), Blocks.HOPPER.defaultBlockState());
            level.setBlockAndUpdate(providerPos.below(3), AEBlocks.INTERFACE.block().defaultBlockState());
            ((FurnaceBlockEntity) level.getBlockEntity(providerPos.below())).setItem(1,
                    new ItemStack(Items.COAL, 64));
            var provider = (AdaptivePatternProviderBlockEntity) level.getBlockEntity(providerPos);
            provider.getProviderInventory().setItemDirect(0, new ItemStack(AEBlocks.PATTERN_PROVIDER.block()));
            provider.getLogic().getPatternInv().setItemDirect(0, PatternDetailsHelper.encodeProcessingPattern(
                    List.of(new GenericStack(AEItemKey.of(Items.SAND), 1)),
                    List.of(new GenericStack(AEItemKey.of(Items.GLASS), 1))));
            provider.getLogic().updatePatterns();
            return false;
        }
        if (!(level.getBlockEntity(providerPos) instanceof AdaptivePatternProviderBlockEntity provider) ||
                !(level.getBlockEntity(providerPos.below(3)) instanceof AENetworkedBlockEntity receiver)) return false;
        if (!provider.getMainNode().isReady() || !receiver.getMainNode().isReady()) return false;
        if (!provider.getProviderStack().is(AEBlocks.PATTERN_PROVIDER.block().asItem()))
            throw new IllegalStateException("Adaptive provider rejected its AE2 provider stack");
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost anchor))
            throw new IllegalStateException("Data Energistics terminal anchor disappeared");
        var node = Arrays.stream(Direction.values()).map(anchor::getGridNode).filter(Objects::nonNull)
                .filter(candidate -> candidate.getGrid() == grid).findFirst().orElse(null);
        if (node == null) return false;
        for (var machine : List.of(provider, receiver)) {
            var child = machine.getMainNode().getNode();
            if (child == null) return false;
            if (child.getGrid() != grid) GridHelper.createConnection(node, child);
        }
        if (!provider.getMainNode().isActive() || !receiver.getMainNode().isActive()) return false;
        if (!stocked) {
            var inserted = grid.getStorageService().getInventory().insert(AEItemKey.of(Items.SAND), 64,
                    Actionable.MODULATE, IActionSource.ofPlayer(player));
            if (inserted != 64) throw new IllegalStateException("Data Energistics sand stock was rejected");
            stocked = true;
        }
        var available = provider.getLogic().getAvailablePatterns();
        var registered = grid.getCraftingService().getCraftingFor(AEItemKey.of(Items.GLASS));
        return available.size() == 1 && registered.size() == 1 && registered.iterator().next() == available.getFirst();
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public AEKey output() { return AEItemKey.of(Items.GLASS); }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) {
        CoreDriverScenario.pumpOutput(player, grid, providerPos.below());
    }
    @Override public void verify(ICraftingCPU cpu) {
        if (providerPos == null) throw new IllegalStateException("Data Energistics provider was never placed");
    }
    @Override public String owner() { return "data_energistics/adaptive-provider"; }
}
