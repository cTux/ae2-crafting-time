package com.ctux.split.guide.driver;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

final class GuideDriverClientPlatform {
    static boolean jeiDiscoveryExpected() { return false; }
    static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                        GuideDriverClient.tick();
                });
    }
    static void selectBook(LocalPlayer player) { player.getInventory().selected = 1; }
    static void selectOrdinaryBook(LocalPlayer player) { player.getInventory().selected = 2; }
    static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
    static CompletableFuture<Void> capture(Minecraft client, Path path) {
        try (var image = net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            image.writeToFile(path);
            return CompletableFuture.completedFuture(null);
        } catch (Exception error) { return CompletableFuture.failedFuture(error); }
    }
}
