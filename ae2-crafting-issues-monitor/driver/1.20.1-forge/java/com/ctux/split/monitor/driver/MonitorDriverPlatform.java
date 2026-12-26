package com.ctux.split.monitor.driver;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;

final class MonitorDriverPlatform {
    static boolean click(Minecraft client, int x, int y) {
        boolean handled = client.screen.mouseClicked(x, y, 0);
        client.screen.mouseReleased(x, y, 0);
        return handled;
    }
    static boolean wheel(Minecraft client) {
        var screen = client.screen;
        return screen.mouseScrolled(screen.width / 2, screen.height / 2, -1);
    }

    static boolean dragToEnd(Minecraft client) {
        var screen = client.screen;
        int x = (screen.width - 292) / 2 + 282, y = (screen.height - 230) / 2 + 43;
        return screen.mouseClicked(x, y, 0) && screen.mouseDragged(x, y + 170, 0, 0, 170)
                && screen.mouseReleased(x, y + 170, 0);
    }

    static void hoverFirst(Minecraft client, boolean hover) {
        var screen = client.screen;
        double scale = client.getWindow().getGuiScale();
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(client.getWindow().getWindow(),
                ((screen.width - 292) / 2.0 + (hover ? 20 : 283)) * scale,
                ((screen.height - 230) / 2.0 + 43) * scale);
    }
    static void selectGuide(net.minecraft.client.player.LocalPlayer player) { player.getInventory().selected = 1; }
    static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.RenderTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                        MonitorDriverClient.tick();
                });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                        MonitorInitialReconnect.tick();
                });
    }
    static java.util.concurrent.CompletableFuture<Void> capture(Minecraft client, Path path) throws Exception {
        try (var image = net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            image.writeToFile(path);
        }
        return java.util.concurrent.CompletableFuture.completedFuture(null);
    }
}
