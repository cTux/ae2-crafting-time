package com.ctux.split.guide;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod(GuideMod.ID)
public final class GuideMod {
    static final String ID = "ae2craftingguide";

    public GuideMod() {
        DeferredRegister<Item> items = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
        items.register("guide", () -> new GuideBook(net.minecraftforge.fml.ModList.get()::isLoaded));
        items.register(FMLJavaModLoadingContext.get().getModEventBus());
        }
}
