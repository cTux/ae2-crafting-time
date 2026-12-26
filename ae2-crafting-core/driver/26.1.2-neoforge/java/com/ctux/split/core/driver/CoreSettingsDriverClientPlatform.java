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
        client.getToastManager().clear();
        client.gui.getChat().clearMessages(true);
    }
    static void maximize(Minecraft client) {
        org.lwjgl.glfw.GLFW.glfwMaximizeWindow(client.getWindow().handle());
    }
    static void parkPointer(Minecraft client) {
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(client.getWindow().handle(),
                client.getWindow().getWidth() - 2, client.getWindow().getHeight() - 2);
    }
    static boolean wheel(net.minecraft.client.gui.screens.Screen screen, int x, int y, int delta) {
        return screen.mouseScrolled(x, y, 0, delta);
    }
    static void drag(net.minecraft.client.gui.screens.Screen screen, int x, int y, int end) {
        var info = new net.minecraft.client.input.MouseButtonInfo(0, 0);
        screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, info), false);
        var event = new net.minecraft.client.input.MouseButtonEvent(x, end, info);
        screen.mouseDragged(event, 0, end - y);
        screen.mouseReleased(event);
    }
    static boolean click(net.minecraft.client.gui.screens.Screen screen, double x, double y) {
        return screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y,
                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
    }
    static CompletableFuture<Void> capture(Minecraft client, Path path) {
        var result = new CompletableFuture<Void>();
        net.minecraft.client.Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> {
            try (image) { image.writeToFile(path); result.complete(null); }
            catch (Exception error) { result.completeExceptionally(error); }
        });
        return result;
    }
    private CoreSettingsDriverClientPlatform() { }
}
