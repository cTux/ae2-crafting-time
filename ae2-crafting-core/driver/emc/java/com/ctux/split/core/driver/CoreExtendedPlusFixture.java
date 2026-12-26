package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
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
        if (!(level.getBlockEntity(mirrorPos) instanceof PatternProviderBlockEntity mirror) ||
                !mirror.getClass().getName().equals(
                        "com.extendedae_plus.content.ae2.MirrorPatternProviderBlockEntity"))
            throw new IllegalStateException("ExtendedAE-Plus mirror entity is missing");
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost host)) return false;
        var anchor = Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
        var node = mirror.getMainNode().getNode();
        if (anchor == null || node == null) return false;
        if (!mirrorCall(mirror, "hasMasterBinding", new Class<?>[0]) &&
                !mirrorCall(mirror, "bindToMaster", new Class<?>[] {GlobalPos.class},
                        GlobalPos.of(level.dimension(), masterPos)))
            throw new IllegalStateException("ExtendedAE-Plus mirror rejected its master");
        if (mirrorMaster(mirror) != master) throw new IllegalStateException("Mirror bound to wrong master");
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

    private static boolean mirrorCall(PatternProviderBlockEntity mirror, String name,
            Class<?>[] parameters, Object... arguments) {
        try {
            return (boolean) mirror.getClass().getMethod(name, parameters).invoke(mirror, arguments);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("ExtendedAE-Plus mirror API " + name + " failed", failure);
        }
    }

    private static Object mirrorMaster(PatternProviderBlockEntity mirror) {
        try {
            return mirror.getClass().getMethod("getMaster").invoke(mirror);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("ExtendedAE-Plus mirror API getMaster failed", failure);
        }
    }
}
