package com.ctux.split.guide.driver;

import java.util.ArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

final class GuideDriverRecipe {
    static ItemStack craft(ServerPlayer player) {
        var recipe = player.serverLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)
                .stream().filter(holder -> holder.id().toString().equals("ae2craftingtime:guide_book"))
                .findFirst().orElseThrow(() -> new IllegalStateException("Guide recipe absent")).value();
        var crystal = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ae2", "certus_quartz_crystal"));
        var items = new ArrayList<ItemStack>();
        items.add(new ItemStack(Items.BOOK));
        items.add(new ItemStack(crystal));
        items.add(new ItemStack(Items.CLOCK));
        while (items.size() < 9) items.add(ItemStack.EMPTY);
        var input = CraftingInput.of(3, 3, items);
        if (!recipe.matches(input, player.serverLevel()))
            throw new IllegalStateException("Guide recipe does not match real ingredients");
        return recipe.assemble(input, player.registryAccess());
    }
}
