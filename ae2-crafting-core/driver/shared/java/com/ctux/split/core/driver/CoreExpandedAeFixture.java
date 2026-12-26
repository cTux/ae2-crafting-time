package com.ctux.split.core.driver;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Focused Expanded AE accelerator sharing the native CPU cluster. */
final class CoreExpandedAeFixture implements CoreAddonFixture {
    private final String owner;
    private final String blockId;
    private final int coProcessors;
    private boolean placed;

    CoreExpandedAeFixture() { this("expandedae", "expandedae:exp_crafting_accelerator_2", 2); }

    CoreExpandedAeFixture(String owner, String blockId, int coProcessors) {
        this.owner = owner;
        this.blockId = blockId;
        this.coProcessors = coProcessors;
    }

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        var acceleratorPos = terminal.west(3);
        var storagePos = terminal.west(2);
        if (!placed) {
            if (!level.isEmptyBlock(acceleratorPos))
                throw new IllegalStateException("Expanded AE accelerator position is occupied");
            CoreDriverPlatform.placeQualified(player, acceleratorPos, blockId);
            placed = true;
            return false;
        }
        if (!(level.getBlockEntity(storagePos) instanceof CraftingBlockEntity storage) ||
                !(level.getBlockEntity(acceleratorPos) instanceof CraftingBlockEntity accelerator)) return false;
        if (!storage.getMainNode().isReady() || !accelerator.getMainNode().isReady()) return false;
        if (storage.getCluster() == null || storage.getCluster() != accelerator.getCluster()) {
            var calculator = new CraftingCPUCalculator(storage);
            calculator.updateBlockEntities(calculator.createCluster(level, acceleratorPos, storagePos),
                    level, acceleratorPos, storagePos);
        }
        return storage.getCluster() != null && storage.getCluster() == accelerator.getCluster() &&
                storage.getCluster().isActive() && storage.getMainNode().getGrid() == grid;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var entity = CoreDriverPlatform.level(player).getBlockEntity(terminal.west(2));
        return entity instanceof CraftingBlockEntity storage ? storage.getCluster() : null;
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (cpu.getCoProcessors() != coProcessors)
            throw new IllegalStateException(owner + " accelerator did not provide " + coProcessors + " co-processors");
    }

    @Override public String owner() { return owner; }
}
