package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorMod;
import java.util.ArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

final class MonitorDriverRecipe {
    static String itemId(net.minecraft.world.item.Item item) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
    }

    static ItemStack verify(ServerPlayer player) {
        String id = "ae2issuesmonitor:monitor";
        var recipes = player.serverLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        if (recipes.stream().anyMatch(holder -> holder.id().toString().equals("ae2issuesmonitor:monitor_without_guide")))
            throw new IllegalStateException("Unexpected comparator recipe");
        var recipe = recipes.stream().filter(holder -> holder.id().toString().equals(id))
                .findFirst().orElseThrow(() -> new IllegalStateException("Monitor route missing: " + id)).value();
        var items = new ArrayList<ItemStack>();
        var quartz = item("ae2:certus_quartz_crystal");
        var fluix = item("ae2:fluix_dust");
        for (int i = 0; i < 9; i++) items.add(i == 4 ? guideBook(player) :
                new ItemStack(i % 2 == 0 ? quartz : fluix));
        var input = CraftingInput.of(3, 3, items);
        var crafted = recipe.assemble(input, player.registryAccess());
        if (!recipe.matches(input, player.serverLevel()) ||
                !crafted.is(MonitorMod.item("ae2issuesmonitor:monitor")))
            throw new IllegalStateException("Monitor route did not craft its actual block: " + id);
        return crafted;
    }

    static ItemStack guideBook(ServerPlayer player) {
        var recipe = player.serverLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)
                .stream().filter(holder -> holder.id().toString().equals("ae2craftingtime:guide_book"))
                .findFirst().orElseThrow(() -> new IllegalStateException("Guide recipe absent")).value();
        var items = new ArrayList<ItemStack>();
        items.add(new ItemStack(Items.BOOK));
        items.add(new ItemStack(item("ae2:certus_quartz_crystal")));
        items.add(new ItemStack(Items.CLOCK));
        while (items.size() < 9) items.add(ItemStack.EMPTY);
        return recipe.assemble(CraftingInput.of(3, 3, items), player.registryAccess());
    }

    private static net.minecraft.world.item.Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}

