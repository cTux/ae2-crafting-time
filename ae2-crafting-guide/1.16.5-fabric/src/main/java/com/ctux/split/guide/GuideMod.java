package com.ctux.split.guide;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

public final class GuideMod implements ModInitializer {
    @Override
    public void onInitialize() {
        Registry.register(
                Registry.ITEM,
                new ResourceLocation("ae2craftingguide", "guide"),
                new GuideBook(FabricLoader.getInstance()::isModLoaded));
    }
}
