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
    static String game() { return "26.1.2"; }
    static void cancel(appeng.api.networking.crafting.ICraftingCPU cpu) { cpu.cancelJob(); }
    static net.minecraft.server.level.ServerLevel level(ServerPlayer player) {
        return (net.minecraft.server.level.ServerLevel) player.level();
    }
    static void inventoryChanged(DriveBlockEntity drive, int slot) {
        drive.onChangeInventory((appeng.util.inv.AppEngInternalInventory) drive.getInternalInventory(), slot);
    }
    static boolean externalJobTracked(appeng.api.networking.crafting.ICraftingCPU cpu) { return false; }
    static void place(ServerPlayer player, BlockPos pos, String id) {
        player.level().setBlockAndUpdate(pos,
                BuiltInRegistries.BLOCK.getValue(Identifier.tryParse("ae2:" + id)).defaultBlockState());
    }
    static void placeQualified(ServerPlayer player, BlockPos pos, String id) {
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.tryParse(id));
        if (block == null || block == net.minecraft.world.level.block.Blocks.AIR)
            throw new IllegalStateException("Missing addon block " + id);
        player.level().setBlockAndUpdate(pos, block.defaultBlockState());
    }
    static net.minecraft.world.item.Item item(String id) {
        var item = BuiltInRegistries.ITEM.getValue(Identifier.tryParse(id));
        if (item == null || item == Items.AIR) throw new IllegalStateException("Missing addon item " + id);
        return item;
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
    static appeng.api.storage.MEStorage cell(DriveBlockEntity drive, int slot) {
        return drive.getOriginalCellInventory(slot);
    }
    static void resourcePattern(PatternProviderBlockEntity provider, appeng.api.stacks.AEKey output, long amount) {
        provider.getLogic().getPatternInv().setItemDirect(0,
                PatternDetailsHelper.encodeProcessingPattern(
                        java.util.List.of(new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)),
                        java.util.List.of(new GenericStack(output, amount))));
        provider.getLogic().updatePatterns();
    }
    static void furnaceCraftingPattern(ServerPlayer player, PatternProviderBlockEntity provider) {
        var recipe = player.level().getServer().getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.id().identifier().toString().equals("minecraft:furnace"))
                .findFirst().orElseThrow();
        var inputs = new net.minecraft.world.item.ItemStack[9];
        java.util.Arrays.setAll(inputs, index -> index == 4 ? net.minecraft.world.item.ItemStack.EMPTY :
                new net.minecraft.world.item.ItemStack(Items.COBBLESTONE));
        provider.getLogic().getPatternInv().setItemDirect(0, PatternDetailsHelper.encodeCraftingPattern(
                new net.minecraft.world.item.crafting.RecipeHolder<>(recipe.id(),
                        (net.minecraft.world.item.crafting.CraftingRecipe) recipe.value()),
                inputs, new net.minecraft.world.item.ItemStack(Items.FURNACE), false, false));
        provider.getLogic().updatePatterns();
    }

    private CoreDriverPlatform() { }
}

