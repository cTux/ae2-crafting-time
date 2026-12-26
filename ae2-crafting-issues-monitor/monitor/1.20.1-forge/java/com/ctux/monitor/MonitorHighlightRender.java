package com.ctux.monitor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;

import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MonitorMod.ID, value = Dist.CLIENT)
public final class MonitorHighlightRender {
    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        var levelDimension = minecraft.level.dimension().location().toString();
        // A broken provider target drops its edge and plate immediately, in
        // this dimension only. Replacement with another block entity and a
        // surviving host without its provider part both count as broken;
        // unloaded chunks stay unknown so reload never clears intact red.
        MonitorHighlightClient.trim(levelDimension,
                pos -> com.ctux.ae2craftingtime.mc1201.ProviderBlockTargets.keepForHighlight(minecraft.level, pos));
        var camera = minecraft.gameRenderer.getMainCamera().getPosition();
        var poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        var consumers = minecraft.renderBuffers().bufferSource();
        var rainbow = MonitorHighlightClient.rainbowRgb();
        var alpha = MonitorHighlightClient.pulseAlpha();
        // Click edges first in their own batch: plate and item writes switch the
        // shared fallback builder to other render types, so a cached lines
        // consumer would not survive until the next position. Each identity
        // keeps its own edge so two locates within 15 seconds stay independent.
        var edges = MonitorHighlightClient.liveEdges();
        var hasEdge = false;
        var lines = consumers.getBuffer(RenderType.lines());
        for (var highlight : edges) {
            if (!levelDimension.equals(highlight.dimensionId())) {
                continue;
            }
            hasEdge = true;
            for (var pos : highlight.positions()) {
                MonitorHighlightShapes.renderThickRainbowBox(poseStack, lines, new AABB(pos).inflate(0.002),
                        rainbow[0], rainbow[1], rainbow[2], alpha);
            }
        }
        if (hasEdge) {
            consumers.endBatch(RenderType.lines());
        }
        for (var beam : MonitorHighlightClient.renderBeams()) {
            if (!levelDimension.equals(beam.dimensionId())) continue;
            MonitorHighlightShapes.renderBeam(poseStack, consumers.getBuffer(MonitorHighlightShapes.beam()),
                    beam.position(), minecraft.level.getMaxBuildHeight(),
                    minecraft.options.renderDistance().get(), alpha);
            consumers.endBatch(MonitorHighlightShapes.beam());
        }

        poseStack.popPose();
    }

    private MonitorHighlightRender() {
    }
}
