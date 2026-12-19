package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import com.extendedae_plus.content.ae2.MirrorPatternProviderBlockEntity;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Only the mirror stays on-grid, so a completed job proves Plus's dispatch path. */
final class CoreExtendedPlusFixture implements CoreAddonFixture {
    private BlockPos mirrorPos;
    private boolean masterDetached;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        var masterPos = terminal.east(4);
        if (!(level.getBlockEntity(masterPos) instanceof PatternProviderBlockEntity master)) return false;
        if (mirrorPos == null) {
            mirrorPos = masterPos.south(2);
            if (!level.isEmptyBlock(mirrorPos) || !level.isEmptyBlock(mirrorPos.below()))
                throw new IllegalStateException("ExtendedAE-Plus mirror space is occupied");
            CoreDriverPlatform.placeQualified(player, mirrorPos, "extendedae_plus:mirror_pattern_provider");
            level.setBlockAndUpdate(mirrorPos.below(), Blocks.FURNACE.defaultBlockState());
            return false;
        }
        if (!(level.getBlockEntity(mirrorPos) instanceof MirrorPatternProviderBlockEntity mirror))
            throw new IllegalStateException("ExtendedAE-Plus mirror entity is missing");
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost host)) return false;
        var anchor = Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
        var node = mirror.getMainNode().getNode();
        if (anchor == null || node == null) return false;
        if (!mirror.hasMasterBinding() && !mirror.bindToMaster(GlobalPos.of(level.dimension(), masterPos)))
            throw new IllegalStateException("ExtendedAE-Plus mirror rejected its master");
        if (mirror.getMaster() != master) throw new IllegalStateException("Mirror bound to wrong master");
        if (node.getGrid() != grid) GridHelper.createConnection(anchor, node);
        if (!node.isActive() || node.getGrid() != grid) return false;
        if (!masterDetached) {
            CoreDriverScenario.detachProvider(player, terminal);
            masterDetached = true;
            return false;
        }
        return !master.getMainNode().isActive() &&
                grid.getCraftingService().getCraftingFor(AEItemKey.of(Items.SMOOTH_STONE)).size() == 1;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) {
        CoreDriverScenario.pumpOutput(player, grid, mirrorPos.below());
    }
    @Override public void verify(ICraftingCPU cpu) {
        if (!masterDetached) throw new IllegalStateException("ExtendedAE-Plus mirror was not isolated");
    }
    @Override public String owner() { return "extendedae_plus/mirror-pattern-provider"; }
}
