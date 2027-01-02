package com.ctux.ae2craftingtime.testdriver;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import cn.dancingsnow.neoecoae.all.NEMultiBlocks;
import cn.dancingsnow.neoecoae.blocks.entity.NEBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationDriveBlockEntity;
import cn.dancingsnow.neoecoae.crafting.execution.ECOCraftingCPU;
import cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockContext;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockRotation;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

class NeoEcoFixture extends AddonCpuFixture<NeoEcoFixture.Placement> {
    private static final BlockPos INTERFACE_OFFSET = new BlockPos(2, 1, 1);

    @Override
    protected Placement place(ServerPlayer player, FixtureMarker marker) {
        if (player == null) {
            throw new IllegalStateException("fixture player is unavailable");
        }
        var level = player.level();
        var terminal =
                new BlockPos(marker.terminal().x(), marker.terminal().y(), marker.terminal().z());
        return new Placement(placeBlueprint(level, terminal, NEMultiBlocks.COMPUTATION_SYSTEM_L9));
    }

    @Override
    protected boolean finish(ServerPlayer player, Placement placement) {
        if (player == null) {
            throw new IllegalStateException("fixture player is unavailable");
        }
        var level = player.level();
        var controller =
                placement.blocks.stream()
                        .map(level::getBlockEntity)
                        .filter(NEBlockEntity.class::isInstance)
                        .map(blockEntity -> (NEBlockEntity<?, ?>) blockEntity)
                        .filter(
                                blockEntity ->
                                        blockEntity
                                                .getClass()
                                                .getName()
                                                .equals(
                                                        "cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationSystemBlockEntity"))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "NeoEco computation controller was not placed"));
        controller.rebuildMultiblock();
        if (!controller.isFormed()) return false;
        var cell =
                new ItemStack(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                                Identifier.fromNamespaceAndPath(
                                        "neoecoae", "eco_computation_cell_l9")));
        placement.blocks.stream()
                .map(level::getBlockEntity)
                .filter(ECOComputationDriveBlockEntity.class::isInstance)
                .map(ECOComputationDriveBlockEntity.class::cast)
                .forEach(drive -> drive.setCellStack(cell));
        return true;
    }

    @Override
    protected ICraftingCPU cpu(ServerPlayer player, Placement placement, IGrid grid) {
        return grid.getCraftingService().getCpus().stream()
                .filter(ECOCraftingCPU.class::isInstance)
                .findFirst()
                .orElse(null);
    }

    private boolean reload;
    private boolean statusRequested;
    private int statusFrames;

    @Override
    boolean observeNativeStatus(
            net.minecraft.client.Minecraft minecraft,
            String outputId,
            boolean completed,
            long priorFrame,
            java.util.function.Consumer<String> screenshot) {
        if (minecraft.screen instanceof appeng.client.gui.me.common.MEStorageScreen<?> storage
                && !statusRequested) {
            var button =
                    ((com.ctux.ae2craftingtime.testdriver.mixin.MEStorageScreenAccessor) storage)
                            .ae2craftingtime_test_driver$statusButton();
            DriverPlatform.click(minecraft, button.getX() + 4, button.getY() + 4);
            statusRequested = true;
        }
        if (!statusRequested
                || !(minecraft.screen
                        instanceof com.lowdragmc.lowdraglib2.gui.holder.ModularUIContainerScreen)
                || ++statusFrames < 10) return false;
        screenshot.accept("neoeco-crafting-status.png");
        return true;
    }

    @Override
    void verifyDispatch(DispatchObservation.Snapshot snapshot) {
        super.verifyDispatch(snapshot);
        if (snapshot.expected() == 1 && snapshot.fastPathCrafts() != 0)
            throw new IllegalStateException("Expected ordinary dispatch");
        reload = true;
    }

    @Override
    boolean reconnectRequested() {
        return reload;
    }

    @Override
    void reconnected() {
        reload = false;
    }

    record Placement(List<BlockPos> blocks) {}

    static List<BlockPos> placeBlueprint(
            Level level,
            BlockPos terminal,
            cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockDefinition definition) {
        var context = findSpace(level, terminal, definition);
        context.blocks.forEach(level::setBlockAndUpdate);
        return List.copyOf(context.blocks.keySet());
    }

    private static BlueprintContext findSpace(
            Level level,
            BlockPos terminal,
            cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockDefinition definition) {
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost terminalHost)) {
            throw new IllegalStateException("fixture terminal is not connected to an AE2 grid");
        }
        IGrid grid =
                Arrays.stream(Direction.values())
                        .map(terminalHost::getGridNode)
                        .filter(Objects::nonNull)
                        .map(node -> node.getGrid())
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "fixture terminal grid is unavailable"));
        for (BlockPos anchor :
                BlockPos.betweenClosed(terminal.offset(-12, -4, -12), terminal.offset(12, 4, 12))) {
            if (!(level.getBlockEntity(anchor) instanceof IInWorldGridNodeHost host)) {
                continue;
            }
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                var node = host.getGridNode(direction);
                if (node == null || node.getGrid() != grid) {
                    continue;
                }
                for (Direction facing :
                        List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
                    var interfaceOffset =
                            MultiBlockRotation.localToWorld(
                                    INTERFACE_OFFSET, BlockPos.ZERO, facing, false);
                    var candidate =
                            blueprint(
                                    level,
                                    anchor.relative(direction).subtract(interfaceOffset),
                                    facing,
                                    definition);
                    if (candidate.blocks.keySet().stream()
                            .allMatch(pos -> level.getBlockState(pos).isAir())) {
                        return candidate;
                    }
                }
            }
        }
        throw new IllegalStateException(
                "no empty space beside the fixture AE2 grid for NeoEco CPU");
    }

    private static BlueprintContext blueprint(
            Level level,
            BlockPos controllerPos,
            Direction facing,
            cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockDefinition definition) {
        var context = new BlueprintContext(level, controllerPos, facing);
        definition.createLevel(context);
        return context;
    }

    private static final class BlueprintContext extends MultiBlockContext {
        private final Level level;
        private final BlockPos controllerPos;
        private final Direction facing;
        private final LinkedHashMap<BlockPos, BlockState> blocks = new LinkedHashMap<>();

        private BlueprintContext(Level level, BlockPos controllerPos, Direction facing) {
            this.level = level;
            this.controllerPos = controllerPos;
            this.facing = facing;
            repeats = 1;
        }

        @Override
        public void setBlock(BlockPos pos, BlockState blockState) {
            var target = MultiBlockRotation.localToWorld(pos, controllerPos, facing, false);
            blocks.put(target, MultiBlockRotation.rotateState(blockState, facing, false));
        }

        @Override
        public Level getLevel() {
            return level;
        }

        @Override
        public List<BlockPos> allBlocks() {
            return List.copyOf(blocks.keySet());
        }

        @Override
        public boolean isFormed() {
            return false;
        }
    }
}
