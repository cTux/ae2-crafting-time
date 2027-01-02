package com.ctux.split.guide;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class GuideMod implements ModInitializer {
    static final String ID = "ae2craftingguide";

    public static boolean loaded(String id) {
        return FabricLoader.getInstance().isModLoaded(id);
    }

    @Override
    public void onInitialize() {
        Registry.register(Registry.ITEM, new ResourceLocation(ID, "guide"), new Book());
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
