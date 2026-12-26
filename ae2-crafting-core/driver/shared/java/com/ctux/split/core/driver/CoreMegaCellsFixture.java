package com.ctux.split.core.driver;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCalculator;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

/** Same standalone 1M MEGA CPU placement used by the historical addon fixture. */
final class CoreMegaCellsFixture implements CoreAddonFixture {
    private static final long STORAGE_BYTES = 1024L * 1024L;
    private final String owner;
    private final String blockId;
    private final String entityClass;
    private BlockPos storagePos;

    CoreMegaCellsFixture() {
        this("megacells", "megacells:1m_crafting_storage", "appeng.blockentity.crafting.CraftingBlockEntity");
    }

    CoreMegaCellsFixture(String owner, String blockId, String entityClass) {
        this.owner = owner;
        this.blockId = blockId;
        this.entityClass = entityClass;
    }

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        if (storagePos == null) {
            storagePos = terminal.west(1).above();
            if (!level.isEmptyBlock(storagePos))
                throw new IllegalStateException("MEGA CPU fixture position is occupied");
            CoreDriverPlatform.placeQualified(player, storagePos, blockId);
            return false;
        }
        if (!(level.getBlockEntity(storagePos) instanceof CraftingBlockEntity storage)) return false;
        if (!storage.getClass().getName().equals(entityClass))
            throw new IllegalStateException(owner + " CPU has the wrong block entity " + storage.getClass().getName());
        if (!storage.getMainNode().isReady()) return false;
        if (!storage.isFormed()) {
            var calculator = new CraftingCPUCalculator(storage);
            calculator.updateBlockEntities(calculator.createCluster(level, storagePos, storagePos),
                    level, storagePos, storagePos);
        }
        if (!(level.getBlockEntity(terminal.west(1)) instanceof IInWorldGridNodeHost anchor))
            throw new IllegalStateException("MEGA CPU anchor disappeared");
        var anchorNode = Arrays.stream(Direction.values()).map(anchor::getGridNode).filter(Objects::nonNull)
                .filter(node -> node.getGrid() == grid).findFirst().orElse(null);
        var storageNode = storage.getMainNode().getNode();
        if (anchorNode == null || storageNode == null) return false;
        if (storageNode.getGrid() != grid) GridHelper.createConnection(anchorNode, storageNode);
        return storage.getCluster() != null && storage.getCluster().isActive() && storageNode.getGrid() == grid;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var entity = CoreDriverPlatform.level(player).getBlockEntity(storagePos);
        return entity instanceof CraftingBlockEntity storage ? storage.getCluster() : null;
    }

    @Override public void verify(ICraftingCPU cpu) {
        if (cpu.getAvailableStorage() != STORAGE_BYTES ||
                !(cpu instanceof appeng.me.cluster.implementations.CraftingCPUCluster cluster) || !cluster.isActive())
            throw new IllegalStateException("MEGA CPU was not the active 1M addon CPU");
    }

    @Override public String owner() { return owner; }
}
