package com.ctux.split.core.driver;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

final class CoreSettingsDriverClientPlatform {
    static void register() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                        CoreSettingsDriverClient.tick();
                });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.ScreenEvent.Render.Post event) ->
                        CoreSettingsDriverClient.rendered(event.getScreen()));
    }
    static net.minecraft.client.gui.screens.Screen openConfigure(Minecraft client, boolean modMenu) {
        var container = net.minecraftforge.fml.ModList.get().getModContainerById("ae2craftingcore").orElseThrow();
        var factory = container.getCustomExtension(net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class)
                .orElseThrow(() -> new IllegalStateException("Forge Core Configure factory absent"));
        return factory.screenFunction().apply(client, client.screen);
    }
    static void sendRaw(byte[] bytes) { com.ctux.split.core.net.CoreSettingsForgeNetwork.send(bytes); }
    static void clearOverlays(Minecraft client) {
        client.getToasts().clear();
        client.gui.getChat().clearMessages(true);
    }
    static void maximize(Minecraft client) {
        org.lwjgl.glfw.GLFW.glfwMaximizeWindow(client.getWindow().getWindow());
    }
    static void parkPointer(Minecraft client) {
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(client.getWindow().getWindow(),
                client.getWindow().getWidth() - 2, client.getWindow().getHeight() - 2);
    }
    static boolean wheel(net.minecraft.client.gui.screens.Screen screen, int x, int y, int delta) {
        return screen.mouseScrolled(x, y, delta);
    }
    static void drag(net.minecraft.client.gui.screens.Screen screen, int x, int y, int end) {
        screen.mouseClicked(x, y, 0);
        screen.mouseDragged(x, end, 0, 0, end - y);
        screen.mouseReleased(x, end, 0);
    }
    static boolean click(net.minecraft.client.gui.screens.Screen screen, double x, double y) {
        return screen.mouseClicked(x, y, 0);
    }
    static CompletableFuture<Void> capture(Minecraft client, Path path) {
        try (var image = net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            image.writeToFile(path);
            return CompletableFuture.completedFuture(null);
        } catch (Exception error) { return CompletableFuture.failedFuture(error); }
    }
    private CoreSettingsDriverClientPlatform() { }
}
