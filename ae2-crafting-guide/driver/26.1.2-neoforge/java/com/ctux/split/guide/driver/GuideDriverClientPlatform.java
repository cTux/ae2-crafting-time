package com.ctux.split.guide.driver;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

final class GuideDriverClientPlatform {
    static boolean jeiDiscoveryExpected() { return true; }
    static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientTickEvent.Post event) ->
                        GuideDriverClient.tick());
    }
    static void selectBook(LocalPlayer player) { player.getInventory().setSelectedSlot(1); }
    static void selectOrdinaryBook(LocalPlayer player) { player.getInventory().setSelectedSlot(2); }
    static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
    static CompletableFuture<Void> capture(Minecraft client, Path path) {
        var result = new CompletableFuture<Void>();
        net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> {
            try (image) { image.writeToFile(path); result.complete(null); }
            catch (Exception error) { result.completeExceptionally(error); }
        });
        return result;
    }
}
