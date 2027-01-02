package com.ctux.ae2craftingtime.testdriver;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

final class CrazyAe2Fixture extends NativeCpuFixture {
    @Override
    protected boolean finish(ServerPlayer player, Placement placement) {
        if (!super.finish(player, placement)) return false;
        var grid =
                ((CraftingBlockEntity) player.serverLevel().getBlockEntity(placement.storage()))
                        .getMainNode()
                        .getGrid();
        var drive =
                grid.getMachines(DriveBlockEntity.class).stream()
                        .filter(candidate -> candidate.getMainNode().isActive())
                        .findFirst()
                        .orElse(null);
        if (drive == null) return false;
        var slots = drive.getInternalInventory();
        if (slots.getStackInSlot(0).isEmpty()) {
            slots.setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
            drive.onChangeInventory(slots, 0);
            return false;
        }
        var inventory = drive.getCellInventory(0);
        if (inventory == null) return false;
        var source = IActionSource.ofPlayer(player);
        var input = AEItemKey.of(Items.COBBLESTONE);
        long required = 16; // One furnace for profiling and one for the follow-up plan.
        long missing = required - inventory.extract(input, required, Actionable.SIMULATE, source);
        if (missing > 0
                && inventory.insert(input, missing, Actionable.MODULATE, source) != missing) {
            throw new IllegalStateException("Could not supply cobblestone for the furnace recipe");
        }
        return true;
    }
}
