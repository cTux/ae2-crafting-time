package com.ctux.monitor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MonitorMod.ID, value = Dist.CLIENT)
public final class MonitorHighlightRender {
    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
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
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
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
