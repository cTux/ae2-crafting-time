package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import cn.dancingsnow.neoecoae.all.NEMultiBlocks;
import cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU;
import cn.dancingsnow.neoecoae.blocks.entity.NEBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationDriveBlockEntity;
import cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockContext;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockRotation;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Server-only NeoEco L9 computation multiblock and real standalone job. */
final class CoreNeoEcoFixture implements CoreAddonFixture {
    private List<BlockPos> blocks;
    private final String variant;

    CoreNeoEcoFixture(String variant) { this.variant = variant; }

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (blocks == null) {
            var controller = terminal.offset(24, 10, 0);
            var context = new Blueprint(level, controller, Direction.NORTH);
            NEMultiBlocks.COMPUTATION_SYSTEM_L9.createLevel(context);
            if (context.blocks.isEmpty()) throw new IllegalStateException("NeoEco L9 blueprint is empty");
            var occupied = context.blocks.keySet().stream().filter(pos -> !level.isEmptyBlock(pos)).count();
            if (occupied != 0 && occupied != context.blocks.size())
                throw new IllegalStateException("NeoEco L9 blueprint is partially occupied");
            if (occupied == 0) context.blocks.forEach(level::setBlockAndUpdate);
            blocks = List.copyOf(context.blocks.keySet());
            return false;
        }
        var controller = blocks.stream().map(level::getBlockEntity)
                .filter(NEBlockEntity.class::isInstance).map(entity -> (NEBlockEntity<?, ?>) entity)
                .filter(entity -> entity.getClass().getName().equals(
                        "cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationSystemBlockEntity"))
                .findFirst().orElseThrow(() -> new IllegalStateException("NeoEco controller disappeared"));
        controller.rebuildMultiblock();
        if (!controller.isFormed()) return false;
        var cell = new ItemStack(CoreDriverPlatform.item("neoecoae:eco_computation_cell_l9"));
        blocks.stream().map(level::getBlockEntity).filter(ECOComputationDriveBlockEntity.class::isInstance)
                .map(ECOComputationDriveBlockEntity.class::cast).forEach(drive -> {
                    var installed = drive.getCellStack();
                    if (installed == null || installed.isEmpty()) drive.setCellStack(cell.copy());
                    installed = drive.getCellStack();
                    if (installed == null || !installed.is(cell.getItem()))
                        throw new IllegalStateException("NeoEco computation drive did not accept its L9 cell");
                });
        var endpoint = blocks.stream().filter(pos -> level.getBlockEntity(pos) instanceof IInWorldGridNodeHost host &&
                CoreDriverCables.hasOpenSide(player, pos, host)).findFirst().orElse(null);
        if (endpoint == null) return false;
        var host = (IInWorldGridNodeHost) level.getBlockEntity(endpoint);
        CoreDriverCables.connect(player, terminal, endpoint, host);
        var addonNode = Arrays.stream(Direction.values()).map(host::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
        if (addonNode == null) return false;
        return addonNode.getGrid() == grid && cpu(player, grid, terminal) != null;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var cpus = grid.getCraftingService().getCpus().stream().filter(ECOCraftingCPU.class::isInstance).toList();
        return cpus.stream().filter(ICraftingCPU::isBusy).findFirst()
                .orElseGet(() -> cpus.stream().findFirst().orElse(null));
    }

    @Override public java.util.UUID submit(ServerPlayer player, IGrid grid, ICraftingCPU cpu, ICraftingPlan plan) {
        var result = grid.getCraftingService().submitJob(plan, null, cpu,
                false, IActionSource.ofPlayer(player));
        if (!result.successful()) throw new IllegalStateException("NeoEco standalone job rejected: " + result);
        var active = grid.getCraftingService().getCpus().stream().filter(ECOCraftingCPU.class::isInstance)
                .filter(ICraftingCPU::isBusy).toList();
        if (active.size() != 1)
            throw new IllegalStateException("NeoEco submission has " + active.size() + " busy native CPUs");
        if (variant.equals("neoeco-external") && !CoreDriverPlatform.externalJobTracked(active.get(0)))
            throw new IllegalStateException("NeoEco 20.5 external caller did not enter Core's tracked bridge at submit");
        return currentJobId(active.get(0));
    }

    @Override public java.util.UUID currentJobId(ICraftingCPU cpu) {
        if (!(cpu instanceof ECOCraftingCPU nativeCpu) || !cpu.isBusy())
            throw new IllegalStateException("NeoEco job ID requested from an idle or foreign CPU");
        var logic = nativeCpu.getLogic();
        try {
            java.lang.reflect.Method method;
            try { method = logic.getClass().getMethod("getProcessingJobId"); }
            catch (NoSuchMethodException older) { method = logic.getClass().getMethod("getCraftingJobId"); }
            var id = (java.util.UUID) method.invoke(logic);
            if (id == null) throw new IllegalStateException("Busy NeoEco CPU has no native job ID");
            var link = (appeng.api.networking.crafting.ICraftingLink)
                    logic.getClass().getMethod("getLastLink").invoke(logic);
            if (link != null && !id.equals(link.getCraftingID()))
                throw new IllegalStateException("NeoEco job ID and native link disagree");
            return id;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot read NeoEco native job ID", failure);
        }
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (!(cpu instanceof ECOCraftingCPU) || cpu.getAvailableStorage() <= 0)
            throw new IllegalStateException("Selected CPU is not the NeoEco L9 CPU");
    }

    @Override public String owner() { return "neoecoae/" + variant; }

    private static final class Blueprint extends MultiBlockContext {
        private final Level level;
        private final BlockPos controller;
        private final Direction facing;
        private final LinkedHashMap<BlockPos, BlockState> blocks = new LinkedHashMap<>();

        private Blueprint(Level level, BlockPos controller, Direction facing) {
            this.level = level;
            this.controller = controller;
            this.facing = facing;
            repeats = 1;
        }
        @Override public void setBlock(BlockPos pos, BlockState state) {
            var target = MultiBlockRotation.localToWorld(pos, controller, facing, false);
            blocks.put(target, MultiBlockRotation.rotateState(state, facing, false));
        }
        @Override public void setBlockEntity(BlockPos pos, BiFunction<BlockPos, BlockState, BlockEntity> factory) {
            throw new UnsupportedOperationException("NeoEco blueprint supplied an unexpected block entity");
        }
        @Override public Level getLevel() { return level; }
        @Override public List<BlockPos> allBlocks() { return List.copyOf(blocks.keySet()); }
        @Override public boolean isFormed() { return false; }
    }
}
