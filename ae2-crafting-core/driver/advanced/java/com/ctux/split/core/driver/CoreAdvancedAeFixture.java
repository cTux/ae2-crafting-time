package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEParts;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCalculator;
import net.pedroksl.advanced_ae.common.entities.AdvCraftingBlockEntity;

/** Server-only quantum CPU shell and direct AdvancedAE submission. */
final class CoreAdvancedAeFixture implements CoreAddonFixture {
    private BlockPos min;
    private BlockPos corePos;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (min == null) {
            min = terminal.offset(10, 10, 0);
            var max = min.offset(2, 2, 4);
            corePos = min.offset(1, 1, 1);
            if (level.getBlockEntity(corePos) instanceof AdvCraftingBlockEntity) return false;
            for (var part : BlockPos.betweenClosed(min, max))
                if (!level.isEmptyBlock(part)) throw new IllegalStateException("AdvancedAE quantum shell is occupied");
            for (var part : BlockPos.betweenClosed(min, max)) {
                var id = part.equals(min.offset(1, 1, 1)) ? "quantum_core" :
                        part.equals(min.offset(1, 1, 2)) ? "quantum_accelerator" :
                        part.equals(min.offset(1, 1, 3)) ? "data_entangler" : "quantum_structure";
                CoreDriverPlatform.placeQualified(player, part.immutable(), "advanced_ae:" + id);
            }
            return false;
        }
        if (!(level.getBlockEntity(corePos) instanceof AdvCraftingBlockEntity core))
            throw new IllegalStateException("AdvancedAE quantum core was not placed");
        var max = min.offset(2, 2, 4);
        for (var part : BlockPos.betweenClosed(min, max)) {
            if (!(level.getBlockEntity(part) instanceof AdvCraftingBlockEntity entity))
                throw new IllegalStateException("AdvancedAE shell has wrong block entity at " + part);
            if (!entity.getMainNode().isReady()) return false;
        }
        var calculator = new AdvCraftingCPUCalculator(core);
        if (!calculator.verifyInternalStructure(level, min, max))
            throw new IllegalStateException("AdvancedAE quantum shell is structurally invalid");
        if (!core.isFormed()) calculator.updateBlockEntities(calculator.createCluster(level, min, max),
                level, min, max);
        if (!core.isFormed()) return false;
        var cluster = core.getCluster();
        var accelerator = (AdvCraftingBlockEntity) level.getBlockEntity(min.offset(1, 1, 2));
        var entangler = (AdvCraftingBlockEntity) level.getBlockEntity(min.offset(1, 1, 3));
        long totalStorage = core.getStorageBytes() * entangler.getStorageMultiplier();
        long reservedStorage = cluster.getActiveCPUs().stream()
                .mapToLong(ICraftingCPU::getAvailableStorage).sum();
        if (cluster.numBlockEntities() != 45 ||
                cluster.getCoProcessors() != core.getAcceleratorThreads() + accelerator.getAcceleratorThreads() ||
                cluster.getCoProcessors() <= core.getAcceleratorThreads() ||
                totalStorage <= core.getStorageBytes() || reservedStorage < 0 ||
                cluster.getAvailableStorage() + reservedStorage != totalStorage)
            throw new IllegalStateException("AdvancedAE quantum capacity is inconsistent: total=" + totalStorage +
                    " free=" + cluster.getAvailableStorage() + " reserved=" + reservedStorage);
        if (!(level.getBlockEntity(terminal.east(5)) instanceof IInWorldGridNodeHost))
            throw new IllegalStateException("AdvancedAE controller anchor disappeared");
        connectPhysical(player, terminal);
        var coreNode = core.getMainNode().getNode();
        return coreNode != null && coreNode.getGrid() == grid && core.getMainNode().isActive();
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var entity = CoreDriverPlatform.level(player).getBlockEntity(corePos);
        if (!(entity instanceof AdvCraftingBlockEntity core) || core.getCluster() == null) return null;
        var cpu = core.getCluster().getActiveCPUs().stream().filter(ICraftingCPU::isBusy)
                .findFirst().orElseGet(core.getCluster()::getRemainingCapacityCPU);
        if (!cpu.isActive() || cpu.getGrid() != grid)
            throw new IllegalStateException("AdvancedAE CPU is not active in the selected grid");
        return cpu;
    }

    @Override public java.util.UUID submit(ServerPlayer player, IGrid grid, ICraftingCPU cpu, ICraftingPlan plan) {
        var core = (AdvCraftingBlockEntity) CoreDriverPlatform.level(player).getBlockEntity(corePos);
        var cluster = core.getCluster();
        var result = cluster.submitJob(grid, plan, IActionSource.ofPlayer(player), null);
        var busy = cluster.getActiveCPUs().stream().filter(ICraftingCPU::isBusy).toList();
        if (!result.successful() || busy.size() != 1)
            throw new IllegalStateException("AdvancedAE direct CPU submission failed: " + result.errorCode() +
                    " busy=" + busy.size());
        return currentJobId(busy.get(0));
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (!cpu.getClass().getName().contains("advanced_ae"))
            throw new IllegalStateException("Selected CPU is not AdvancedAE");
    }

    @Override public boolean holdReady(ICraftingCPU cpu) {
        return cpu.isBusy() && cpu instanceof net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPU advanced &&
                advanced.craftingLogic.getWaitingFor(appeng.api.stacks.AEItemKey.of(
                        net.minecraft.world.item.Items.SMOOTH_STONE)) > 0;
    }

    @Override public String owner() { return "advanced_ae"; }

    /** Real cable survives a world copy; an in-memory GridHelper edge does not. */
    private static void connectPhysical(ServerPlayer player, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        var start = terminal.east(5).north();
        var path = new ArrayList<BlockPos>();
        for (int dy = 0; dy <= 10; dy++) path.add(start.above(dy));
        for (int dx = 1; dx <= 4; dx++) path.add(start.offset(dx, 10, 0));
        path.add(start.offset(4, 10, 1));
        var cable = AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT);
        for (var pos : path) {
            if (level.getBlockEntity(pos) instanceof CableBusBlockEntity) continue;
            if (!level.isEmptyBlock(pos))
                throw new IllegalStateException("AdvancedAE permanent cable path is occupied at " + pos);
            PartHelper.setPart(level, pos, null, player, cable);
        }
    }
}
