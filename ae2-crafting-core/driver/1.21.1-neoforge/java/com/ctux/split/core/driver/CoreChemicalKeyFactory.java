package com.ctux.split.core.driver;

import appeng.api.stacks.AEKey;
import me.ramidzkh.mekae2.ae2.MekanismKey;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.resources.ResourceLocation;

final class CoreChemicalKeyFactory {
    static AEKey oxygen() {
        var chemical = MekanismAPI.CHEMICAL_REGISTRY.get(ResourceLocation.tryParse("mekanism:oxygen"));
        if (chemical == null) throw new IllegalStateException("Mekanism oxygen is unavailable");
        return MekanismKey.of(new ChemicalStack(MekanismAPI.CHEMICAL_REGISTRY.wrapAsHolder(chemical), 1));
    }
    private CoreChemicalKeyFactory() { }
}
