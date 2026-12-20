package com.ctux.monitor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = MonitorMod.ID, value = Dist.CLIENT)
public final class MonitorHighlightRender {
    @net.neoforged.bus.api.SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        var dimension = minecraft.level.dimension().identifier().toString();
        var camera = minecraft.gameRenderer.getMainCamera().position();
        MonitorHighlightClient.trim(dimension,
                pos -> com.ctux.ae2craftingtime.mc1201.ProviderBlockTargets.keepForHighlight(minecraft.level, pos));
        var consumers = minecraft.renderBuffers().bufferSource();
        var rainbow = MonitorHighlightClient.rainbowRgb();
        var alpha = (int) (MonitorHighlightClient.pulseAlpha() * 255);
        var argb = alpha << 24 | (int) (rainbow[0] * 255) << 16 |
                (int) (rainbow[1] * 255) << 8 | (int) (rainbow[2] * 255);
        var lines = consumers.getBuffer(RenderTypes.lines());
        boolean drew = false;
        for (var edge : MonitorHighlightClient.liveEdges()) {
            if (!dimension.equals(edge.dimensionId())) continue;
            for (var pos : edge.positions()) {
                MonitorHighlightShapes.renderThickRainbowBox(event.getPoseStack(), lines,
                        pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z,
                        argb, MonitorHighlightShapes.LINE_WIDTH);
                drew = true;
            }
        }
        if (drew) consumers.endBatch(RenderTypes.lines());
        var beam = consumers.getBuffer(MonitorBeamRenderType.TYPE);
        for (var target : MonitorHighlightClient.renderBeams()) {
            if (!dimension.equals(target.dimensionId())) continue;
            var pos = target.position();
            MonitorHighlightShapes.renderBeam(event.getPoseStack(), beam,
                    pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z,
                    pos.getY(), minecraft.level.getMaxY() + 1,
                    minecraft.options.renderDistance().get(), argb);
        }
        consumers.endBatch(MonitorBeamRenderType.TYPE);
    }
}
