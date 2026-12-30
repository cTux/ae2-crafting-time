package com.ctux.ae2craftingtime.testdriver;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Stock one furnace craft and its follow-up estimate on the positive CPU grid. */
final class CpuCraftInputs {
    private static final int REQUIRED = 2 * 8;

    static void prepare(IGrid grid, ServerPlayer player) {
        var available = available(grid, player);
        System.out.println("AE2CT CPU fixture cobblestone before setup=" + available);
        if (available == REQUIRED) return;
        addCell(grid, AEItems.ITEM_CELL_1K.stack());
    }

    static void addCell(IGrid grid, ItemStack cell) {
        var drive = grid.getMachines(DriveBlockEntity.class).stream()
                .filter(candidate -> candidate.getMainNode().isActive()).findFirst().orElseThrow();
        var inventory = drive.getInternalInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            if (!inventory.getStackInSlot(slot).isEmpty()) continue;
            inventory.setItemDirect(slot, cell);
            return;
        }
        throw new IllegalStateException("CPU fixture needs an empty drive slot");
    }

    static boolean ready(IGrid grid, ServerPlayer player) {
        long missing = REQUIRED - available(grid, player);
        if (missing == 0) return true;
        grid.getStorageService().getInventory().insert(AEItemKey.of(Items.COBBLESTONE), missing,
                Actionable.MODULATE, IActionSource.ofPlayer(player));
        grid.getStorageService().invalidateCache();
        return available(grid, player) == REQUIRED;
    }

    private static long available(IGrid grid, ServerPlayer player) {
        return grid.getStorageService().getInventory().extract(AEItemKey.of(Items.COBBLESTONE), REQUIRED,
                Actionable.SIMULATE, IActionSource.ofPlayer(player));
    }
}
