package com.ctux.ae2craftingtime.mc1201.legacy.time;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "ae2craftingtime", value = Dist.CLIENT)
public final class TimeDisplay {
    public static int width(AbstractContainerScreen<?> screen) {
        return screen.getXSize();
    }

    public static int left(AbstractContainerScreen<?> screen) {
        return screen.getGuiLeft();
    }

    public static Component label(long seconds) {
        return seconds < 0
                ? new net.minecraft.network.chat.TranslatableComponent("ae2craftingtime.learning")
                : new net.minecraft.network.chat.TranslatableComponent(
                        "ae2craftingtime.seconds", seconds);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.DrawScreenEvent.Post event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen
                && screen.getMenu() instanceof TimedMenu menu
                && menu.craftingSeconds() != 0) {
            var font = Minecraft.getInstance().font;
            var seconds = menu.craftingSeconds();
            var text = label(seconds);
            font.drawShadow(
                    event.getPoseStack(),
                    text,
                    (screen.width - font.width(text)) / 2f,
                    Math.max(1, screen.getGuiTop() - 11),
                    0xFFFFFF);
        }
    }
}
