package com.ctux.split.core.driver;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

final class CoreSettingsDriverClientPlatform {
    static void register() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
                client -> CoreSettingsDriverClient.tick());
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register(
                (client, screen, width, height) ->
                        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register(
                                (rendered, graphics, mouseX, mouseY, delta) ->
                                        CoreSettingsDriverClient.rendered(rendered)));
    }
    static net.minecraft.client.gui.screens.Screen openConfigure(Minecraft client, boolean modMenu) {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu") != modMenu)
            throw new IllegalStateException("Fabric Mod Menu case disagrees with installed mods");
        if (modMenu) return CoreSettingsDriverModMenu.open(client);
        return com.ctux.split.core.client.CoreClientSettings.configure(client.screen);
    }
    static void sendRaw(byte[] bytes) {
        var buffer = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        buffer.writeByteArray(bytes);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                com.ctux.split.core.net.CoreSettingsFabricNetwork.TO_SERVER, buffer);
    }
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
