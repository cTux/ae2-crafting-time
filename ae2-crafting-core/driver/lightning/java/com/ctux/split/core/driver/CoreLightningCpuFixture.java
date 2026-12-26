package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import com.moakiee.ae2lt.block.TianshuSupercomputerControllerBlock;
import com.moakiee.ae2lt.blockentity.TianshuSupercomputerControllerBlockEntity;
import com.moakiee.ae2lt.blockentity.TianshuSupercomputerPortBlockEntity;
import com.moakiee.ae2lt.crafting.timewheel.TimeWheelCraftingCPU;
import com.moakiee.ae2lt.logic.tianshu.TianshuAutoBuildPlan;
import com.moakiee.ae2lt.logic.tianshu.TianshuMultiblockComponent;
import com.moakiee.ae2lt.logic.tianshu.TianshuMultiblockScanner;
import com.moakiee.ae2lt.registry.ModBlocks;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The maintained pre-26 Lightning Tech Tianshu time-wheel CPU. */
final class CoreLightningCpuFixture implements CoreAddonFixture {
    private BlockPos controllerPos;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (controllerPos == null) {
            var facing = Direction.NORTH;
            var controller = terminal.offset(40, 2, 0);
            if (level.getBlockEntity(controller) instanceof TianshuSupercomputerControllerBlockEntity) {
                controllerPos = controller;
                return false;
            }
            var blocks = new LinkedHashMap<BlockPos, BlockState>();
            blocks.put(controller, ((Block) ModBlocks.TIANSHU_SUPERCOMPUTER_CONTROLLER.get()).defaultBlockState()
                    .setValue(TianshuSupercomputerControllerBlock.FACING, facing));
            for (var part : TianshuAutoBuildPlan.create(pos -> TianshuMultiblockComponent.AIR).placements()) {
                Block block = switch (part.target()) {
                    case CASING -> ModBlocks.TIANSHU_SUPERCOMPUTER_CASING.get();
                    case COOLING -> ModBlocks.PHASE_CHANGE_COOLING_UNIT.get();
                    case GLASS -> ModBlocks.TIANSHU_SUPERCOMPUTER_GLASS.get();
                    case PORT -> ModBlocks.TIANSHU_SUPERCOMPUTER_PORT.get();
                };
                blocks.put(TianshuMultiblockScanner.worldPos(controller, part.localPos(), facing),
                        block.defaultBlockState());
            }
            for (var pos : BlockPos.betweenClosed(2, 2, 2, 4, 4, 4)) {
                Block block = pos.equals(new BlockPos(3, 3, 3)) ?
                        ModBlocks.MULTIDIMENSIONAL_SUPERCOMPUTING_UNIT.get() : ModBlocks.TIANSHU_BLANK_UNIT.get();
                blocks.put(TianshuMultiblockScanner.worldPos(controller, pos, facing), block.defaultBlockState());
            }
            if (blocks.keySet().stream().anyMatch(pos -> !level.isEmptyBlock(pos)))
                throw new IllegalStateException("Lightning Tech Tianshu shell is occupied");
            blocks.forEach(level::setBlockAndUpdate);
            controllerPos = controller;
            return false;
        }
        if (!(level.getBlockEntity(controllerPos) instanceof TianshuSupercomputerControllerBlockEntity controller))
            throw new IllegalStateException("Lightning Tech controller disappeared");
        controller.scanNow();
        if (!controller.isFormed()) throw new IllegalStateException("Lightning Tech Tianshu did not form: " +
                controller.issueText());
        if (!(level.getBlockEntity(controller.getPortPos()) instanceof TianshuSupercomputerPortBlockEntity port))
            throw new IllegalStateException("Lightning Tech port disappeared");
        if (!port.getMainNode().isReady()) return false;
        if (!CoreDriverCables.hasOpenSide(player, controller.getPortPos(), port)) return false;
        CoreDriverCables.connect(player, terminal, controller.getPortPos(), port);
        var portNode = port.getMainNode().getNode();
        return portNode != null && portNode.getGrid() == grid && controller.isCpuActive() &&
                controller.getGrid() == grid;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var entity = CoreDriverPlatform.level(player).getBlockEntity(controllerPos);
        if (!(entity instanceof TianshuSupercomputerControllerBlockEntity controller)
                || !controller.isCpuActive() || controller.getGrid() != grid) return null;
        var pool = controller.getTimeWheelCraftingCpuPool();
        var busy = pool.getActiveCpus().stream().filter(ICraftingCPU::isBusy).toList();
        if (busy.size() > 1) throw new IllegalStateException("Lightning Tech has multiple busy native CPUs");
        return busy.isEmpty() ? pool : busy.get(0);
    }

    @Override public java.util.UUID submit(ServerPlayer player, IGrid grid, ICraftingCPU cpu, ICraftingPlan plan) {
        var controller = (TianshuSupercomputerControllerBlockEntity) CoreDriverPlatform.level(player)
                .getBlockEntity(controllerPos);
        var result = grid.getCraftingService().submitJob(plan, null,
                controller.getTimeWheelCraftingCpuPool(), false, IActionSource.ofPlayer(player));
        var busy = controller.getTimeWheelCraftingCpuPool().getActiveCpus().stream().filter(ICraftingCPU::isBusy).count();
        if (!result.successful() || busy != 1)
            throw new IllegalStateException("Lightning Tech time-wheel CPU did not receive one busy job: " + busy);
        return currentJobId(controller.getTimeWheelCraftingCpuPool().getActiveCpus().stream()
                .filter(ICraftingCPU::isBusy).findFirst().orElseThrow());
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (!cpu.getClass().getName().contains("ae2lt"))
            throw new IllegalStateException("Selected CPU is not Lightning Tech");
    }

    @Override public Object estimateScope(ICraftingCPU cpu) {
        if (!(cpu instanceof TimeWheelCraftingCPU active) || !active.isBusy())
            throw new IllegalStateException("Lightning Tech estimate scope is not a busy native CPU");
        return active.getCraftingLogic();
    }

    @Override public String owner() { return "ae2lt/time-wheel"; }
}
