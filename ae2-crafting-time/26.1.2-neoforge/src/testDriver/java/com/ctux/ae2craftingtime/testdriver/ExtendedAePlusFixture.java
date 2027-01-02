package com.ctux.ae2craftingtime.testdriver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Only the mirror can dispatch the isolated master's furnace pattern. */
final class ExtendedAePlusFixture extends AddonCpuFixture<BlockPos> {
    @Override
    protected BlockPos place(ServerPlayer player, FixtureMarker marker) {
        var level = player.level();
        var pos =
                new BlockPos(
                        marker.terminal().x() + 2, marker.terminal().y(), marker.terminal().z());
        var block =
                BuiltInRegistries.BLOCK
                        .getOptional(
                                Identifier.fromNamespaceAndPath(
                                        "extendedae_plus", "mirror_pattern_provider"))
                        .orElseThrow();
        var original = (PatternProviderBlockEntity) level.getBlockEntity(pos);
        var patterns = original.getLogic().getPatternInv();
        var pattern = patterns.getStackInSlot(0).copy();
        patterns.setItemDirect(0, ItemStack.EMPTY);
        level.setBlockAndUpdate(
                pos.south(2), AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        var master = (PatternProviderBlockEntity) level.getBlockEntity(pos.south(2));
        master.getLogic().getPatternInv().setItemDirect(0, pattern);
        master.getLogic().updatePatterns();
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        return pos;
    }

    @Override
    protected boolean finish(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        var mirror = (PatternProviderBlockEntity) level.getBlockEntity(pos);
        var master = (PatternProviderBlockEntity) level.getBlockEntity(pos.south(2));
        var node = mirror.getMainNode().getNode();
        if (node == null || !master.getMainNode().isReady()) return false;
        try {
            var type = mirror.getClass();
            if (!(boolean) type.getMethod("hasMasterBinding").invoke(mirror)
                    && !(boolean)
                            type.getMethod("bindToMaster", GlobalPos.class)
                                    .invoke(
                                            mirror,
                                            GlobalPos.of(
                                                    level.dimension(), master.getBlockPos()))) {
                throw new IllegalStateException("Plus mirror rejected the master");
            }
            if (type.getMethod("getMaster").invoke(mirror) != master) {
                throw new IllegalStateException("Plus mirror bound to the wrong provider");
            }
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Plus mirror API unavailable", failure);
        }
        var terminal = (IInWorldGridNodeHost) level.getBlockEntity(pos.west(2));
        var source = terminal.getGridNode(Direction.NORTH);
        if (node.getGrid() != source.getGrid()) GridHelper.createConnection(source, node);
        return node.isActive()
                && !master.getMainNode().isActive()
                && source.getGrid()
                                .getCraftingService()
                                .getCraftingFor(AEItemKey.of(Items.FURNACE))
                                .size()
                        == 1;
    }

    @Override
    protected ICraftingCPU cpu(ServerPlayer player, BlockPos pos, IGrid grid) {
        return grid.getCraftingService().getCpus().stream()
                .filter(cpu -> !cpu.isBusy())
                .findFirst()
                .orElse(null);
    }
}
