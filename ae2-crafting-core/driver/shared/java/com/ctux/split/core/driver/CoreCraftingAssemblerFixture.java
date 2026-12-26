package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Genuine crafting pattern executed by the addon molecular assembler. */
final class CoreCraftingAssemblerFixture implements CoreAddonFixture {
    private final String owner;
    private final String blockId;
    private boolean configured;

    CoreCraftingAssemblerFixture(String owner, String blockId) {
        this.owner = owner;
        this.blockId = blockId;
    }

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        var providerPos = terminal.east(4);
        var assemblerPos = providerPos.above();
        if (!(level.getBlockEntity(providerPos) instanceof PatternProviderBlockEntity provider)) return false;
        if (!configured) {
            if (!level.isEmptyBlock(assemblerPos))
                throw new IllegalStateException(owner + " assembler position is occupied");
            CoreDriverPlatform.placeQualified(player, assemblerPos, blockId);
            CoreDriverPlatform.furnaceCraftingPattern(player, provider);
            var inserted = grid.getStorageService().getInventory().insert(AEItemKey.of(Items.COBBLESTONE), 64,
                    Actionable.MODULATE, IActionSource.ofPlayer(player));
            if (inserted != 64) throw new IllegalStateException(owner + " recipe input was rejected");
            configured = true;
            return false;
        }
        if (!(level.getBlockEntity(assemblerPos) instanceof IInWorldGridNodeHost assembler)) return false;
        var providerNode = provider.getMainNode().getNode();
        var addonNode = Arrays.stream(Direction.values()).map(assembler::getGridNode).filter(Objects::nonNull)
                .findFirst().orElse(null);
        if (providerNode == null || addonNode == null) return false;
        if (addonNode.getGrid() != grid) GridHelper.createConnection(providerNode, addonNode);
        var registered = grid.getCraftingService().getCraftingFor(AEItemKey.of(Items.FURNACE));
        return provider.getMainNode().isActive() && addonNode.isActive() &&
                addonNode.getGrid() == grid && registered.size() == 1;
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public AEKey output() { return AEItemKey.of(Items.FURNACE); }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) { }
    @Override public void verify(ICraftingCPU cpu) {
        if (!configured) throw new IllegalStateException(owner + " assembler pattern was never configured");
    }
    @Override public String owner() { return owner; }
}
