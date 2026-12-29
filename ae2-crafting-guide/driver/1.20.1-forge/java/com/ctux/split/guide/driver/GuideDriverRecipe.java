package com.ctux.split.guide.driver;

import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;

final class GuideDriverRecipe {
    static ItemStack craft(ServerPlayer player) {
        var recipe = player.serverLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)
                .stream().filter(candidate -> candidate.getId().toString().equals("ae2craftingtime:guide_book"))
                .findFirst().orElseThrow(() -> new IllegalStateException("Guide recipe absent"));
        var crystal = ForgeRegistries.ITEMS.getValue(java.util.Objects.requireNonNull(ResourceLocation.tryBuild("ae2", "certus_quartz_crystal")));
        var input = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
        input.setItem(0, new ItemStack(Items.BOOK));
        input.setItem(1, new ItemStack(crystal));
        input.setItem(2, new ItemStack(Items.CLOCK));
        if (!recipe.matches(input, player.serverLevel()))
            throw new IllegalStateException("Guide recipe does not match real ingredients");
        return recipe.assemble(input, player.level().registryAccess());
    }
}
