package com.ctux.ae2craftingtime.mc1201.legacy.time;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.Screen;

public final class TimeDisplay implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register(
                (client, screen, width, height) ->
                        ScreenEvents.afterRender(screen).register(TimeDisplay::render));
    }

    public static Component label(long seconds) {
        return seconds < 0
                ? Component.translatable("ae2craftingtime.learning")
                : Component.translatable("ae2craftingtime.seconds", seconds);
    }

    private static void render(Screen current, PoseStack pose, int x, int y, float delta) {
        if (current instanceof AbstractContainerScreen<?> screen
                && screen.getMenu() instanceof TimedMenu menu
                && menu.craftingSeconds() != 0) {
            var font = Minecraft.getInstance().font;
            var seconds = menu.craftingSeconds();
            var text = label(seconds);
            font.drawShadow(
                    pose,
                    text,
                    (screen.width - font.width(text)) / 2f,
                    Math.max(1, ((com.ctux.ae2craftingtime.mc1201.legacy.time.mixin.ContainerTop) screen).craftingTop() - 11),
                    0xFFFFFF);
        }
    }
}
