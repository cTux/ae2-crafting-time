package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorMod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;

final class MonitorDriverRecipe {
    static String itemId(net.minecraft.world.item.Item item) {
        return ForgeRegistries.ITEMS.getKey(item).toString();
    }

    static ItemStack verify(ServerPlayer player) {
        var recipes = player.serverLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        var id = "ae2issuesmonitor:monitor";
        var recipe = recipes.stream().filter(candidate -> candidate.getId().toString().equals(id))
                .findFirst().orElseThrow(() -> new IllegalStateException("Monitor route missing: " + id));
        var input = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
        var quartz = item("ae2:certus_quartz_crystal");
        var fluix = item("ae2:fluix_dust");
        for (int slot : new int[] {0, 2, 6, 8}) input.setItem(slot, new ItemStack(quartz));
        for (int slot : new int[] {1, 3, 5, 7}) input.setItem(slot, new ItemStack(fluix));
        input.setItem(4, guideBook(player));
        var crafted = recipe.assemble(input, player.level().registryAccess());
        if (!recipe.matches(input, player.serverLevel()) ||
                !crafted.is(MonitorMod.item("ae2issuesmonitor:monitor")))
            throw new IllegalStateException("Monitor route did not craft its actual block: " + id);
        return crafted;
    }

    static ItemStack guideBook(ServerPlayer player) {
        var recipe = player.serverLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)
                .stream().filter(candidate -> candidate.getId().toString().equals("ae2craftingtime:guide_book"))
                .findFirst().orElseThrow(() -> new IllegalStateException("Guide recipe absent"));
        var input = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
        input.setItem(0, new ItemStack(Items.BOOK));
        input.setItem(1, new ItemStack(item("ae2:certus_quartz_crystal")));
        input.setItem(2, new ItemStack(Items.CLOCK));
        return recipe.assemble(input, player.level().registryAccess());
    }

    private static net.minecraft.world.item.Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(java.util.Objects.requireNonNull(ResourceLocation.tryParse(id)));
    }
}


