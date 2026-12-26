package com.ctux.split.guide.driver;

import java.util.ArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

final class GuideDriverRecipe {
    static ItemStack craft(ServerPlayer player) {
        var input = input();
        var recipeHolder = player.level().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level())
                .orElseThrow(() -> new IllegalStateException("Guide recipe absent"));
        if (!recipeHolder.id().identifier().toString().equals("ae2craftingtime:guide_book"))
            throw new IllegalStateException("Guide ingredients matched a different recipe");
        var recipe = recipeHolder.value();
        if (!recipe.matches(input, player.level()))
            throw new IllegalStateException("Guide recipe does not match real ingredients");
        return recipe.assemble(input);
    }

    private static CraftingInput input() {
        var crystal = BuiltInRegistries.ITEM.get(Identifier.fromNamespaceAndPath("ae2", "certus_quartz_crystal"))
                .orElseThrow(() -> new IllegalStateException("AE2 certus quartz crystal absent"));
        var items = new ArrayList<ItemStack>();
        items.add(new ItemStack(Items.BOOK));
        items.add(new ItemStack(crystal));
        items.add(new ItemStack(Items.CLOCK));
        while (items.size() < 9) items.add(ItemStack.EMPTY);
        return CraftingInput.of(3, 3, items);
    }
}
