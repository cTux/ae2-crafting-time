package com.ctux.monitor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;

public final class MonitorClient implements net.fabricmc.api.ClientModInitializer {
    @Override
    public void onInitializeClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(
                MonitorMod.menu(), MonitorScreen::new);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                MonitorHighlightNetwork.ID,
                (client, handler, buffer, sender) -> {
                    var packet = MonitorHighlightPacket.read(buffer);
                    client.execute(() -> MonitorHighlightClient.accept(packet));
                });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> MonitorHighlightClient.clear());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(
                MonitorClient::render);
    }

    private static void render(
            net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || MonitorHighlightClient.liveEdges().isEmpty()) return;
        var dimension = level.dimension().location().toString();
        MonitorHighlightClient.trim(
                dimension,
                pos ->
                        !level.isLoaded(pos)
                                || level.getBlockEntity(pos)
                                        instanceof appeng.api.networking.IInWorldGridNodeHost);
        var camera = event.camera().getPosition();
        var pose = event.matrixStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        var buffers = mc.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(RenderType.lines());
        var rgb = MonitorHighlightClient.rainbowRgb();
        for (var beam : MonitorHighlightClient.renderBeams()) {
            if (!dimension.equals(beam.dimensionId())) continue;
            var pos = beam.position();
            var box = new AABB(pos).inflate(0.01);
            LevelRenderer.renderLineBox(pose, lines, box, rgb[0], rgb[1], rgb[2], 1);
            LevelRenderer.renderLineBox(
                    pose,
                    lines,
                    box.deflate(0.45, 0, 0.45)
                            .expandTowards(0, level.getMaxBuildHeight() - pos.getY(), 0),
                    1,
                    0.1f,
                    0.1f,
                    MonitorHighlightClient.pulseAlpha());
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }
}
