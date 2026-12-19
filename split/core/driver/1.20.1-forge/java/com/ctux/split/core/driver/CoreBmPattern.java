package com.ctux.split.core.driver;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import com.edgemq.bmaddon.ae2.BloodAltarPatternDetails;
import com.edgemq.bmaddon.blockentity.BloodAltarAssemblerBlockEntity;
import com.edgemq.bmaddon.item.BloodAltarPatternItem;
import com.edgemq.bmaddon.registry.BMAddonItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import wayoftime.bloodmagic.common.recipe.BloodMagicRecipeType;

final class CoreBmPattern {
    static AEKey install(IGrid grid, ServerLevel level, BloodAltarAssemblerBlockEntity assembler) {
        var recipe = level.getRecipeManager().getAllRecipesFor(BloodMagicRecipeType.ALTAR.get()).stream()
                .filter(candidate -> ((Recipe<?>) candidate).getId().toString()
                        .equals("bloodmagic:altar/bucket_life"))
                .filter(candidate -> candidate.getMinimumTier() <= assembler.getBloodMagicRecipeTierLimit())
                .filter(candidate -> candidate.getInput().getItems().length > 0 && !candidate.getOutput().isEmpty())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No usable Blood Magic altar recipe"));
        var input = recipe.getInput().getItems()[0].copy();
        input.setCount(1);
        var pattern = new ItemStack(BMAddonItems.BLOOD_ALTAR_PATTERN.get());
        BloodAltarPatternItem.encode(pattern, recipe, input);
        var details = BloodAltarPatternDetails.create(level, pattern, recipe)
                .orElseThrow(() -> new IllegalStateException("BM pattern decode failed"));
        assembler.getPatternInventory().setItemDirect(0, pattern);
        assembler.onChangeInventory(assembler.getPatternInventory(), 0);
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
