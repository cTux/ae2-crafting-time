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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

final class CoreDriverPlatform {
    static String game() { return "1.20.1"; }
    static void cancel(appeng.api.networking.crafting.ICraftingCPU cpu) {
        try {
            // The compile baseline (AE2 15.0.10) names this cancel(); staged 15.1/15.4 name it cancelJob().
            java.lang.reflect.Method cancel;
            try {
                cancel = cpu.getClass().getMethod("cancelJob");
            } catch (NoSuchMethodException olderAe2) {
                cancel = cpu.getClass().getMethod("cancel");
            }
            cancel.invoke(cpu);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Native AE2 CPU cancellation failed", failure);
        }
    }
    static net.minecraft.server.level.ServerLevel level(ServerPlayer player) { return player.serverLevel(); }
    static boolean externalJobTracked(appeng.api.networking.crafting.ICraftingCPU cpu) {
        return com.ctux.ae2craftingtime.mc1201.ProfilerBridge.tracksExternalJob(cpu);
    }
    static void place(ServerPlayer player, BlockPos pos, String id) {
        player.serverLevel().setBlockAndUpdate(pos,
                player.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BLOCK).get(ResourceLocation.tryParse("ae2:" + id)).defaultBlockState());
    }
    static void placeQualified(ServerPlayer player, BlockPos pos, String id) {
        var block = player.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BLOCK).get(ResourceLocation.tryParse(id));
        if (block == net.minecraft.world.level.block.Blocks.AIR)
            throw new IllegalStateException("Missing addon block " + id);
        player.serverLevel().setBlockAndUpdate(pos, block.defaultBlockState());
    }
    static net.minecraft.world.item.Item item(String id) {
        var item = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .registryOrThrow(net.minecraft.core.registries.Registries.ITEM).get(ResourceLocation.tryParse(id));
        if (item == Items.AIR) throw new IllegalStateException("Missing addon item " + id);
        return item;
    }

    static boolean stock(DriveBlockEntity drive, appeng.api.networking.IGrid grid) {
        if (drive.getInternalInventory().getStackInSlot(0).isEmpty())
            drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        var cell = drive.getCellInventory(0);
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
                PatternDetailsHelper.encodeProcessingPattern(new GenericStack[] {input}, new GenericStack[] {output}));
        provider.getLogic().updatePatterns();
    }
    static appeng.api.storage.MEStorage cell(DriveBlockEntity drive, int slot) {
        return drive.getOriginalCellInventory(slot);
    }
    static void resourcePattern(PatternProviderBlockEntity provider, appeng.api.stacks.AEKey output, long amount) {
        provider.getLogic().getPatternInv().setItemDirect(0,
                PatternDetailsHelper.encodeProcessingPattern(
                        new GenericStack[] {new GenericStack(AEItemKey.of(Items.COBBLESTONE), 1)},
                        new GenericStack[] {new GenericStack(output, amount)}));
        provider.getLogic().updatePatterns();
    }
    static void furnaceCraftingPattern(ServerPlayer player, PatternProviderBlockEntity provider) {
        var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) player.serverLevel().getRecipeManager()
                .byKey(ResourceLocation.tryParse("minecraft:furnace")).orElseThrow();
        var inputs = new net.minecraft.world.item.ItemStack[9];
        java.util.Arrays.setAll(inputs, index -> index == 4 ? net.minecraft.world.item.ItemStack.EMPTY :
                new net.minecraft.world.item.ItemStack(Items.COBBLESTONE));
        provider.getLogic().getPatternInv().setItemDirect(0, PatternDetailsHelper.encodeCraftingPattern(
                recipe, inputs, new net.minecraft.world.item.ItemStack(Items.FURNACE), false, false));
        provider.getLogic().updatePatterns();
    }

    private CoreDriverPlatform() { }
}

