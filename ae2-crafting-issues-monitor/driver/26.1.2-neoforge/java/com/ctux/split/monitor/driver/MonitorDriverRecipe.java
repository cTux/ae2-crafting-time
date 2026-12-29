package com.ctux.split.monitor.driver;

import com.ctux.monitor.MonitorMod;
import java.util.ArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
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
        var input = input(guideBook(player));
        var holder = player.level().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level())
                .orElseThrow(() -> new IllegalStateException("Monitor route absent: " + id));
        var crafted = holder.value().assemble(input);
        if (!id.equals(holder.id().identifier().toString()) ||
                !crafted.is(MonitorMod.item("ae2issuesmonitor:monitor")))
            throw new IllegalStateException("Monitor route matched another result: " + id);
        return crafted;
    }

    private static CraftingInput input(ItemStack center) {
        var quartz = item("ae2:certus_quartz_crystal");
        var fluix = item("ae2:fluix_dust");
        var items = new ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) items.add(i == 4 ? center :
                new ItemStack(i % 2 == 0 ? quartz : fluix));
        return CraftingInput.of(3, 3, items);
    }

    static ItemStack guideBook(ServerPlayer player) {
        var items = new ArrayList<ItemStack>();
        items.add(new ItemStack(Items.BOOK));
        items.add(new ItemStack(item("ae2:certus_quartz_crystal")));
        items.add(new ItemStack(Items.CLOCK));
        while (items.size() < 9) items.add(ItemStack.EMPTY);
        var input = CraftingInput.of(3, 3, items);
        var holder = player.level().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level())
                .orElseThrow(() -> new IllegalStateException("Guide recipe absent"));
        if (!"ae2craftingtime:guide_book".equals(holder.id().identifier().toString()))
            throw new IllegalStateException("Guide ingredients matched another recipe");
        return holder.value().assemble(input);
    }

    private static net.minecraft.world.item.Item item(String id) {
        return BuiltInRegistries.ITEM.get(Identifier.parse(id)).orElseThrow().value();
    }
}

