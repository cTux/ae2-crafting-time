package com.ctux.split.guide;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class GuideBook extends Item {
    private final java.util.function.Predicate<String> installed;

    public GuideBook(java.util.function.Predicate<String> installed) {
        super(new Properties().stacksTo(1).tab(CreativeModeTab.TAB_MISC));
        this.installed = installed;
    }

    @Override
    public String getDescriptionId() {
        return "item.ae2craftingtime.guide";
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) GuideClient.open(installed);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
