package com.ctux.backport.time;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

public final class ProviderMarkers {
    private static final Map<UUID, DelayNotice> plates = new LinkedHashMap<>();

    private record Marker(DelayNotice notice, long expires) {}

    private static final Map<UUID, Marker> markers = new LinkedHashMap<>();
    private static java.lang.ref.WeakReference<Object> connection =
            new java.lang.ref.WeakReference<>(null);

    private static void refresh() {
        Object next = Minecraft.getInstance().getConnection();
        if (next != connection.get()) {
            plates.clear();
            markers.clear();
            connection = new java.lang.ref.WeakReference<>(next);
        }
    }

    static void accept(DelayNotice notice) {
        refresh();
        if (notice.mode == DelayNotice.CLEAR) {
            plates.remove(notice.id);
            return;
        }
        if (notice.positions.isEmpty()) return;
        if (notice.mode == DelayNotice.PLATE) {
            if (plates.size() >= 100) plates.remove(plates.keySet().iterator().next());
            plates.put(notice.id, notice);
        } else {
            var previous = markers.get(notice.id);
            if (previous != null
                    && previous.notice().mode == DelayNotice.BEAM
                    && notice.mode == DelayNotice.BORDER
                    && System.nanoTime() - previous.expires() < 0) return;
            if (markers.size() >= 100) markers.remove(markers.keySet().iterator().next());
            markers.put(notice.id, new Marker(notice, System.nanoTime() + 15_000_000_000L));
        }
    }

    public static void render(PoseStack pose) {
        refresh();
        if (pose == null || plates.isEmpty() && markers.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long now = System.nanoTime();
        markers.values().removeIf(m -> now - m.expires() >= 0);
        var buffers = mc.renderBuffers().bufferSource();
        var camera = mc.gameRenderer.getMainCamera();
        var eye = camera.getPosition();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        String dimension = mc.level.dimension().location().toString();
        for (var plate : plates.values()) {
            if (!dimension.equals(plate.dimension)) continue;
            for (long packed : plate.positions) {
                BlockPos p = BlockPos.of(packed);
                if (!mc.level.hasChunkAt(p)) continue;
                LevelRenderer.renderLineBox(
                        pose,
                        buffers.getBuffer(RenderType.lines()),
                        new AABB(p).inflate(.01),
                        1,
                        .08f,
                        .08f,
                        1);
                pose.pushPose();
                // Face the viewer even when another machine is stacked above this provider.
                var center = net.minecraft.world.phys.Vec3.atCenterOf(p);
                var icon = center.add(eye.subtract(center).normalize().scale(.93));
                pose.translate(icon.x, icon.y, icon.z);
                pose.mulPose(camera.rotation());
                pose.scale(.5f, .5f, .5f);
                mc.getItemRenderer()
                        .renderStatic(
                                new ItemStack(Registry.ITEM.get(plate.item)),
                                ItemTransforms.TransformType.FIXED,
                                15728880,
                                OverlayTexture.NO_OVERLAY,
                                pose,
                                buffers);
                pose.popPose();
            }
        }
        int color = java.awt.Color.HSBtoRGB((now % 2_000_000_000L) / 2_000_000_000f, 1, 1);
        for (var marker : markers.values()) {
            var notice = marker.notice();
            if (!dimension.equals(notice.dimension)) continue;
            for (long packed : notice.positions) {
                BlockPos p = BlockPos.of(packed);
                var lines = buffers.getBuffer(RenderType.lines());
                if (now / 250_000_000L % 2 == 0)
                    LevelRenderer.renderLineBox(
                            pose,
                            lines,
                            new AABB(p).inflate(.03),
                            ((color >> 16) & 255) / 255f,
                            ((color >> 8) & 255) / 255f,
                            (color & 255) / 255f,
                            1);
                if (notice.mode == DelayNotice.BEAM)
                    LevelRenderer.renderLineBox(
                            pose,
                            lines,
                            new AABB(
                                    p.getX() + .4,
                                    p.getY() + 1,
                                    p.getZ() + .4,
                                    p.getX() + .6,
                                    256,
                                    p.getZ() + .6),
                            1,
                            .05f,
                            .05f,
                            1);
            }
        }
        buffers.endBatch();
        pose.popPose();
    }

    private ProviderMarkers() {}
}
