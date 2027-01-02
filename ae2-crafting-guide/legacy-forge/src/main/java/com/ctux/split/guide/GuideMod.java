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

    public static boolean loaded(String id) {
        return net.minecraftforge.fml.ModList.get().isLoaded(id);
    }

    public GuideMod() {
        var items = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
        items.register("guide", Book::new);
        items.register(FMLJavaModLoadingContext.get().getModEventBus());
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) GuideClient.initialize();
    }

    private static final class Book extends Item {
        Book() {
            super(new Properties().stacksTo(1).tab(CreativeModeTab.TAB_MISC));
        }

        @Override
        public String getDescriptionId() {
            return "item.ae2craftingtime.guide";
        }

        @Override
        public InteractionResultHolder<ItemStack> use(
                Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) GuideClient.open();
            return InteractionResultHolder.sidedSuccess(
                    player.getItemInHand(hand), level.isClientSide());
        }
    }
}
