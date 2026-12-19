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
import appeng.blockentity.storage.DriveBlockEntity;
import java.util.Arrays;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A real furnace pattern whose sole cobblestone source is an AE2 Things DISK. */
final class CoreDiskFixture implements CoreAddonFixture {
    private boolean configured;

    @Override public boolean prepare(ServerPlayer player, IGrid grid, BlockPos terminal) {
        var level = CoreDriverPlatform.level(player);
        var providerPos = terminal.east(4);
        var assemblerPos = providerPos.above();
        if (!(level.getBlockEntity(providerPos) instanceof PatternProviderBlockEntity provider) ||
                !(level.getBlockEntity(terminal.east(2)) instanceof DriveBlockEntity drive)) return false;
        if (!configured) {
            if (!level.isEmptyBlock(assemblerPos)) throw new IllegalStateException("DISK assembler area is occupied");
            CoreDriverPlatform.placeQualified(player, assemblerPos, "ae2:molecular_assembler");
            CoreDriverPlatform.furnaceCraftingPattern(player, provider);
            var inventory = drive.getInternalInventory();
            if (!inventory.getStackInSlot(1).isEmpty())
                throw new IllegalStateException("DISK drive slot is occupied");
            inventory.setItemDirect(1, new ItemStack(CoreDriverPlatform.item("ae2things:disk_drive_1k")));
            CoreDriverPlatform.inventoryChanged(drive, 1);
            configured = true;
            return false;
        }
        var cell = CoreDriverPlatform.cell(drive, 1);
        if (cell == null) return false;
        if (!cell.getClass().getName().equals("io.github.projectet.ae2things.storage.DISKCellInventory"))
            throw new IllegalStateException("AE2 Things DISK storage was not mounted: " + cell.getClass().getName());
        var cobble = AEItemKey.of(Items.COBBLESTONE);
        var source = IActionSource.ofPlayer(player);
        long available = cell.extract(cobble, 64, Actionable.SIMULATE, source);
        if (available < 64) {
            long inserted = cell.insert(cobble, 64 - available, Actionable.MODULATE, source);
            if (inserted != 64 - available)
                throw new IllegalStateException("AE2 Things DISK rejected its crafting input");
            grid.getStorageService().invalidateCache();
        }
        if (!(level.getBlockEntity(assemblerPos) instanceof IInWorldGridNodeHost assembler)) return false;
        var providerNode = provider.getMainNode().getNode();
        var assemblerNode = Arrays.stream(Direction.values()).map(assembler::getGridNode)
                .filter(Objects::nonNull).findFirst().orElse(null);
        if (providerNode == null || assemblerNode == null) return false;
        if (assemblerNode.getGrid() != grid) GridHelper.createConnection(providerNode, assemblerNode);
        return assemblerNode.isActive() && assemblerNode.getGrid() == grid &&
                cell.extract(cobble, 64, Actionable.SIMULATE, source) == 64 &&
                grid.getCraftingService().isCraftable(AEItemKey.of(Items.FURNACE));
    }

    @Override public ICraftingCPU cpu(ServerPlayer player, IGrid grid, BlockPos terminal) {
        return grid.getCraftingService().getCpus().stream().filter(candidate -> !candidate.isBusy())
                .findFirst().orElse(null);
    }
    @Override public AEKey output() { return AEItemKey.of(Items.FURNACE); }
    @Override public void pump(ServerPlayer player, IGrid grid, BlockPos terminal) { }
    @Override public String owner() { return "ae2things/disk-storage"; }
    @Override public void verify(ICraftingCPU cpu) {
        if (!configured) throw new IllegalStateException("DISK storage path was not configured");
    }
}
