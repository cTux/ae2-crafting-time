package com.ctux.backport.core;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.helpers.DualityInterface;
import appeng.helpers.IInterfaceHost;
import appeng.me.cache.CraftingGridCache;
import appeng.tile.misc.InterfaceTileEntity;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Evidence for the current CPU job only. Never infer probability from returned quantities. */
public final class Sawmill {
    private final Map<Item, ICraftingPatternDetails> producers = new HashMap<>();
    private final Map<Item, Integer> observations = new HashMap<>();

    public Sawmill(Collection<ICraftingPatternDetails> patterns) {
        for (var pattern : patterns)
            for (var output : pattern.getOutputs()) {
                if (output == null) continue;
                var item = output.getItem();
                producers.put(item, producers.containsKey(item) ? null : pattern);
            }
    }

    public void dispatch(IGrid grid, IAEItemStack output) {
        var item = output.getItem();
        var pattern = producers.get(item);
        if (pattern == null
                || pattern.isCraftable()
                || pattern.canSubstitute()
                || pattern.getInputs().size() != 1
                || pattern.getInputs().get(0) == null
                || pattern.getOutputs().size() < 2) return;
        int chance = detect(grid, pattern, output);
        observations.merge(item, chance, (a, b) -> a.equals(b) ? a : 0);
    }

    public int chance(IAEItemStack output) {
        return observations.getOrDefault(output.getItem(), 0);
    }

    private static int detect(IGrid grid, ICraftingPatternDetails pattern, IAEItemStack output) {
        ICraftingGrid service = grid.getCache(ICraftingGrid.class);
        if (!(service instanceof CraftingGridCache cache)) return 0;
        var providers = cache.getMediums(pattern).iterator();
        if (!providers.hasNext()) return 0;
        var medium = providers.next();
        if (providers.hasNext()) return 0;
        var tile =
                medium instanceof IInterfaceHost host
                        ? host.getTileEntity()
                        : medium instanceof DualityInterface dual ? dual.getTile() : null;
        if (!(tile instanceof InterfaceTileEntity provider) || provider.getTargets().size() != 1)
            return 0;
        var level = provider.getLevel();
        var target = provider.getBlockPos().relative(provider.getTargets().iterator().next());
        if (level == null || !level.hasChunkAt(target)) return 0;
        var machine = level.getBlockEntity(target);
        if (machine == null
                || !machine.getClass()
                        .getName()
                        .equals("mekanism.common.tile.machine.TileEntityPrecisionSawmill"))
            return 0;
        try {
            return recipe(level, pattern.getInputs().get(0), output);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            // Mekanism is optional. Unknown recipe APIs give no evidence.
            return 0;
        }
    }

    private static int recipe(Level level, IAEItemStack input, IAEItemStack output)
            throws ReflectiveOperationException {
        var type = Class.forName("mekanism.common.recipe.MekanismRecipeType");
        var sawing = type.getField("SAWING").get(null);
        var recipes = (List<?>) type.getMethod("getRecipes", Level.class).invoke(sawing, level);
        if (recipes.size() > 512) return 0;
        var api = Class.forName("mekanism.api.recipes.SawmillRecipe");
        var test = api.getMethod("test", ItemStack.class);
        var stack = input.createItemStack();
        Object match = null;
        for (var recipe : recipes) {
            if (!Boolean.TRUE.equals(test.invoke(recipe, stack))) continue;
            if (match != null) return 0;
            match = recipe;
        }
        if (match == null) return 0;
        var ingredient = api.getMethod("getInput").invoke(match);
        var needed =
                Class.forName("mekanism.api.recipes.inputs.InputIngredient")
                        .getMethod("getNeededAmount", Object.class);
        if (((Number) needed.invoke(ingredient, stack)).longValue() != input.getStackSize())
            return 0;
        var secondary = (List<?>) api.getMethod("getSecondaryOutputDefinition").invoke(match);
        if (secondary.size() != 1
                || !ItemStack.matches((ItemStack) secondary.get(0), output.createItemStack()))
            return 0;
        for (var main : (List<?>) api.getMethod("getMainOutputDefinition").invoke(match)) {
            if (((ItemStack) main).getItem() == output.getItem()) return 0;
        }
        double chance = ((Number) api.getMethod("getSecondaryChance").invoke(match)).doubleValue();
        return chance > 0 && chance < 1 ? (int) Math.round(chance * 10000) : 0;
    }
}
