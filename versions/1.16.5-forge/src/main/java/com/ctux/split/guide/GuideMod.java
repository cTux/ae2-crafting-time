package com.ctux.split.guide;

import net.minecraft.world.item.Item;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod(GuideMod.ID)
public final class GuideMod {
    static final String ID = "ae2craftingguide";

    public GuideMod() {
        DeferredRegister<Item> items = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
        items.register(
                "guide", () -> new GuideBook(net.minecraftforge.fml.ModList.get()::isLoaded));
        items.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
