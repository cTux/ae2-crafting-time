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
    static boolean wheel(Minecraft client) {
        var screen = client.screen;
        return screen.mouseScrolled(screen.width / 2, screen.height / 2, 0, -1);
    }

    static boolean dragToEnd(Minecraft client) {
        var screen = client.screen;
        int x = (screen.width - 292) / 2 + 282, y = (screen.height - 230) / 2 + 43;
        var button = new net.minecraft.client.input.MouseButtonInfo(0, 0);
        var start = new net.minecraft.client.input.MouseButtonEvent(x, y, button);
        var end = new net.minecraft.client.input.MouseButtonEvent(x, y + 170, button);
        return screen.mouseClicked(start, false) && screen.mouseDragged(end, 0, 170)
                && screen.mouseReleased(end);
    }

    static void hoverFirst(Minecraft client, boolean hover) {
        var screen = client.screen;
        double scale = client.getWindow().getGuiScale();
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(client.getWindow().handle(),
                ((screen.width - 292) / 2.0 + (hover ? 20 : 283)) * scale,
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
