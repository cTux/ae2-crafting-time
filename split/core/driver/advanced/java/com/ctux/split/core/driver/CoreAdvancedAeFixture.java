package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
        if (cluster.numBlockEntities() != 45 ||
                cluster.getCoProcessors() != core.getAcceleratorThreads() + accelerator.getAcceleratorThreads() ||
                cluster.getCoProcessors() <= core.getAcceleratorThreads() ||
                cluster.getAvailableStorage() != core.getStorageBytes() * entangler.getStorageMultiplier() ||
                cluster.getAvailableStorage() <= core.getStorageBytes())
            throw new IllegalStateException("AdvancedAE quantum upgrades did not affect CPU capacity");
        if (!(level.getBlockEntity(terminal) instanceof IInWorldGridNodeHost anchor))
            throw new IllegalStateException("AdvancedAE terminal anchor disappeared");
        var anchorNode = Arrays.stream(Direction.values()).map(anchor::getGridNode).filter(Objects::nonNull)
                .filter(node -> node.getGrid() == grid).findFirst().orElse(null);
        var coreNode = core.getMainNode().getNode();
        if (anchorNode == null || coreNode == null) return false;
        if (coreNode.getGrid() != grid) GridHelper.createConnection(anchorNode, coreNode);
        return coreNode.getGrid() == grid && core.getMainNode().isActive();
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
        if (!result.successful() || cluster.getActiveCPUs().size() != 1)
            throw new IllegalStateException("AdvancedAE direct CPU submission failed: " + result.errorCode());
        if (result.link() == null) throw new IllegalStateException("AdvancedAE job has no native AE2 link");
        return result.link().getCraftingID();
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (!cpu.getClass().getName().contains("advanced_ae"))
            throw new IllegalStateException("Selected CPU is not AdvancedAE");
    }

    @Override public String owner() { return "advanced_ae"; }
}
