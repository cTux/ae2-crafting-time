package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.atir.molecularmanipulator.blockentity.OmniComputationCoreBlockEntity;
import com.atir.molecularmanipulator.blockentity.OmniComputationStructure;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Real OmniSequence structure and native CPU on a connected AE2 grid. */
final class CoreOmniSequenceFixture implements CoreAddonFixture {
    private static final List<Integer> DISTANCES = List.of(40, 56, 72);
    private BlockPos controller;
    private Direction facing;
    private OmniComputationCoreBlockEntity selectedCore;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = player.serverLevel();
        if (controller == null) place(level, terminal);
        if (!(level.getBlockEntity(controller) instanceof OmniComputationCoreBlockEntity core))
            throw new IllegalStateException("OmniSequence computation controller disappeared");
        if (!core.getMainNode().isReady()) return false;
        core.refreshStructureNow();
        if (!core.isStructureFormed()) {
            var state = OmniComputationStructure.inspect(level, controller, facing);
            throw new IllegalStateException("OmniSequence structure failed: correct=" + state.correct()
                    + " missing=" + state.missing() + " conflicts=" + state.conflicts());
        }
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost host)) return false;
        var node = Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
        var coreNode = core.getMainNode().getNode();
        if (node == null || coreNode == null) return false;
        if (coreNode.getGrid() != grid) GridHelper.createConnection(node, coreNode);
        core.serverTick();
        return coreNode.getGrid() == grid && cpu(player, grid, terminal) != null;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        if (!(player.serverLevel().getBlockEntity(controller) instanceof OmniComputationCoreBlockEntity core))
            return null;
        core.serverTick();
        selectedCore = core;
        return core.allCpus().stream().filter(candidate -> candidate.isActive() &&
                candidate.getGrid() == grid && !candidate.isBusy()).findFirst().orElse(null);
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (!(cpu instanceof CraftingCPUCluster cluster) || selectedCore == null ||
                selectedCore.allCpus().stream().noneMatch(candidate -> candidate == cluster))
            throw new IllegalStateException("OmniSequence-owned CPU was not selected: " + cpu.getClass().getName());
    }
    @Override public String owner() { return "molecularmanipulator/omni-computation"; }

    private void place(ServerLevel level, BlockPos terminal) {
        for (int distance : DISTANCES) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                var candidate = terminal.relative(direction, distance).above(2);
                var blocks = new LinkedHashMap<BlockPos, BlockState>();
                boolean clear = true;
                for (var part : OmniComputationStructure.parts()) {
                    var pos = OmniComputationStructure.worldPos(candidate, direction, part);
                    if (!level.getBlockState(pos).isAir()) { clear = false; break; }
                    if (part.type() != OmniComputationStructure.PartType.AIR) {
                        var block = OmniComputationStructure.block(part.type()).defaultBlockState();
                        if (part.type() == OmniComputationStructure.PartType.CONTROLLER)
                            block = block.setValue(HorizontalDirectionalBlock.FACING, direction);
                        blocks.put(pos.immutable(), block);
                    }
                }
                if (clear) {
                    blocks.forEach((pos, state) -> level.setBlock(pos, state, 2));
                    controller = candidate;
                    facing = direction;
                    return;
                }
            }
        }
        throw new IllegalStateException("No empty space for OmniSequence structure");
    }
}
