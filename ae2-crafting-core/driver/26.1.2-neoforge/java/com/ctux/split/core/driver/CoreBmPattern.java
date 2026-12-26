package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import com.edgemq.bmaddon.ae2.BloodAltarPatternDetails;
import com.edgemq.bmaddon.blockentity.BloodAltarAssemblerBlockEntity;
import com.edgemq.bmaddon.item.BloodAltarPatternItem;
import com.edgemq.bmaddon.registry.BMAddonItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import com.breakinblocks.neovitae.api.recipe.AraVitaeRecipe;

final class CoreBmPattern {
    static AEKey install(IGrid grid, ServerLevel level, BloodAltarAssemblerBlockEntity assembler) {
        var recipe = level.getServer().getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.value() instanceof AraVitaeRecipe value
                        && holder.id().identifier().toString().equals("neovitae:ara_vitae/sands_of_vitae")
                        && value.getMinTier() <= assembler.getBloodMagicRecipeTierLimit()
                        && !value.getInput().isEmpty() && !value.getResult().isEmpty())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No usable NeoVitae altar recipe"));
        var value = (AraVitaeRecipe) recipe.value();
        var input = BuiltInRegistries.ITEM.stream().map(ItemStack::new)
                .filter(value.getInput()::test).findFirst().orElseThrow();
        input.setCount(1);
        var pattern = new ItemStack(BMAddonItems.BLOOD_ALTAR_PATTERN.get());
        BloodAltarPatternItem.encode(pattern, recipe.id().identifier(), value, input);
        var details = BloodAltarPatternDetails.create(level, pattern, recipe.id().identifier(), value)
                .orElseThrow(() -> new IllegalStateException("BM pattern decode failed"));
        assembler.getPatternInventory().setItemDirect(0, pattern);
        stock(grid, details);
        return details.getPrimaryOutput().what();
    }
    private static void stock(IGrid grid, BloodAltarPatternDetails details) {
        var storage = grid.getStorageService().getInventory();
        for (var requirement : details.getInputs()) {
            var stack = requirement.getPossibleInputs()[0];
            var amount = stack.amount() * requirement.getMultiplier();
            if (storage.insert(stack.what(), amount, Actionable.MODULATE, IActionSource.empty()) != amount)
                throw new IllegalStateException("BM altar ingredient rejected: " + stack.what());
        }
    }
}
