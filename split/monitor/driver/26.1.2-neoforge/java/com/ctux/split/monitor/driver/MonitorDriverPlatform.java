package com.ctux.split.monitor.driver;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;

final class MonitorDriverPlatform {
    static boolean click(Minecraft client, int x, int y) {
        var event = new net.minecraft.client.input.MouseButtonEvent(x, y,
                new net.minecraft.client.input.MouseButtonInfo(0, 0));
        boolean handled = client.screen.mouseClicked(event, false);
        client.screen.mouseReleased(event);
        return handled;
    }
    static void hoverFirst(Minecraft client) {
        var screen = client.screen;
        double scale = client.getWindow().getGuiScale();
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(client.getWindow().handle(),
                ((screen.width - 292) / 2.0 + 20) * scale,
                ((screen.height - 230) / 2.0 + 43) * scale);
    }
    static void selectGuide(net.minecraft.client.player.LocalPlayer player) { player.getInventory().setSelectedSlot(1); }
    static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) ->
                        MonitorDriverClient.tick());
    }
    static java.util.concurrent.CompletableFuture<Void> capture(Minecraft client, Path path) {
        var result = new java.util.concurrent.CompletableFuture<Void>();
        net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> {
            try (image) { image.writeToFile(path); result.complete(null); }
            catch (Exception error) { result.completeExceptionally(error); }
        });
        return result;
    }
}
