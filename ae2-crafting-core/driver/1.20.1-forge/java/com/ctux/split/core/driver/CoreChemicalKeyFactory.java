package com.ctux.split.core.driver;

import appeng.api.stacks.AEKey;
import me.ramidzkh.mekae2.ae2.MekanismKey;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.GasStack;
import net.minecraft.resources.ResourceLocation;

final class CoreChemicalKeyFactory {
    static AEKey oxygen() {
        var gas = MekanismAPI.gasRegistry().getValue(ResourceLocation.tryParse("mekanism:oxygen"));
        if (gas == null || gas.isEmptyType()) throw new IllegalStateException("Mekanism oxygen is unavailable");
        return MekanismKey.of(new GasStack(gas, 1));
    }
    private CoreChemicalKeyFactory() { }
}
