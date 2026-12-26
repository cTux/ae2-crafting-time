package com.ctux.monitor;

public final class MonitorClient implements net.fabricmc.api.ClientModInitializer {
    @Override public void onInitializeClient() {
        net.minecraft.client.gui.screens.MenuScreens.register(MonitorMod.menu(), MonitorScreen::new);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                MonitorHighlightNetwork.ID, (client, handler, buffer, sender) -> {
                    var packet = MonitorHighlightPacket.read(buffer);
                    client.execute(() -> MonitorHighlightClient.accept(packet));
                });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> MonitorHighlightClient.clear());
        var consumers = net.minecraft.client.renderer.MultiBufferSource.immediate(
                new com.mojang.blaze3d.vertex.BufferBuilder(256));
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            var client = net.minecraft.client.Minecraft.getInstance();
            if (client.level == null) return;
            var dimension = client.level.dimension().location().toString();
            MonitorHighlightClient.trim(dimension,
                    pos -> com.ctux.ae2craftingtime.mc1201.ProviderBlockTargets.keepForHighlight(client.level, pos));
            var camera = context.camera().getPosition();
            var pose = context.matrixStack();
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            var rgb = MonitorHighlightClient.rainbowRgb();
            var alpha = MonitorHighlightClient.pulseAlpha();
            for (var edge : MonitorHighlightClient.liveEdges()) {
                if (!dimension.equals(edge.dimensionId())) continue;
                for (var pos : edge.positions())
                    MonitorHighlightShapes.renderThickRainbowBox(pose,
                            consumers.getBuffer(net.minecraft.client.renderer.RenderType.lines()),
                            new net.minecraft.world.phys.AABB(pos).inflate(0.002),
                            rgb[0], rgb[1], rgb[2], alpha);
            }
            consumers.endBatch(net.minecraft.client.renderer.RenderType.lines());
            for (var beam : MonitorHighlightClient.renderBeams()) {
                if (!dimension.equals(beam.dimensionId())) continue;
                MonitorHighlightShapes.renderBeam(pose,
                        consumers.getBuffer(MonitorHighlightShapes.beam()),
                        beam.position(), client.level.getMaxBuildHeight(),
                        client.options.renderDistance().get(), alpha);
                consumers.endBatch(MonitorHighlightShapes.beam());
            }
            pose.popPose();
        });
    }
}
