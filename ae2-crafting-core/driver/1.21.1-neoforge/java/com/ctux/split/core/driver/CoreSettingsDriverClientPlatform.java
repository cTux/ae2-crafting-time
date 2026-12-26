package com.ctux.split.core.driver;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

final class CoreSettingsDriverClientPlatform {
    static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientTickEvent.Post event) ->
                        CoreSettingsDriverClient.tick());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) ->
                        CoreSettingsDriverClient.rendered(event.getScreen()));
    }
    static net.minecraft.client.gui.screens.Screen openConfigure(Minecraft client, boolean modMenu) {
        var container = net.neoforged.fml.ModList.get().getModContainerById("ae2craftingcore").orElseThrow();
        var factory = container.getCustomExtension(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class)
                .orElseThrow(() -> new IllegalStateException("NeoForge Core Configure factory absent"));
        return factory.createScreen(container, client.screen);
    }
    static void sendRaw(byte[] bytes) { com.ctux.split.core.net.CoreSettingsNeoNetwork.send(bytes); }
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
        return screen.mouseScrolled(x, y, 0, delta);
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
