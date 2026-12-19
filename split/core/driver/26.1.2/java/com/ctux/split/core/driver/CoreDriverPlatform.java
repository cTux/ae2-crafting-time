package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

final class CoreDriverPlatform {
    static void cancel(appeng.api.networking.crafting.ICraftingCPU cpu) { cpu.cancelJob(); }
    static net.minecraft.server.level.ServerLevel level(ServerPlayer player) {
        return (net.minecraft.server.level.ServerLevel) player.level();
    }
    static void place(ServerPlayer player, BlockPos pos, String id) {
        player.level().setBlockAndUpdate(pos,
                BuiltInRegistries.BLOCK.getValue(Identifier.tryParse("ae2:" + id)).defaultBlockState());
    }

    static boolean stock(DriveBlockEntity drive, appeng.api.networking.IGrid grid) {
        if (drive.getInternalInventory().getStackInSlot(0).isEmpty())
            drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        var cell = drive.getOriginalCellInventory(0);
        if (cell == null) return false;
        var inventory = grid.getStorageService().getInventory();
        var stone = AEItemKey.of(Items.STONE);
        var available = inventory.getAvailableStacks().get(stone);
        if (available < 128)
            inventory.insert(stone, 128 - available, Actionable.MODULATE, IActionSource.empty());
        return inventory.getAvailableStacks().get(stone) >= 128;
    }

    static void pattern(PatternProviderBlockEntity provider) {
        var input = new GenericStack(AEItemKey.of(Items.STONE), 1);
        var output = new GenericStack(AEItemKey.of(Items.SMOOTH_STONE), 1);
        provider.getLogic().getPatternInv().setItemDirect(0,
                PatternDetailsHelper.encodeProcessingPattern(java.util.List.of(input), java.util.List.of(output)));
        provider.getLogic().updatePatterns();
    }

    private CoreDriverPlatform() { }
}

