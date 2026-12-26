package com.ctux.monitor;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Client-only transient manual-locate beams. A disconnect clears the entire view. */
public final class MonitorHighlightClient {
    public record Edge(String dimensionId, List<BlockPos> positions, long expiresAt) { }
    public record Beam(String dimensionId, BlockPos position) { }
    private static final List<Edge> EDGES = new ArrayList<>();

    private MonitorHighlightClient() { }

    public static void accept(MonitorHighlightPacket packet) {
        EDGES.add(new Edge(packet.dimensionId(), packet.positions(), System.currentTimeMillis() + 15000L));
    }

    public static void clear() { EDGES.clear(); }

    public static void trim(String dimension, java.util.function.Predicate<BlockPos> keep) {
        EDGES.replaceAll(edge -> dimension.equals(edge.dimensionId()) ?
                new Edge(edge.dimensionId(), edge.positions().stream().filter(keep).toList(), edge.expiresAt()) : edge);
        EDGES.removeIf(edge -> edge.positions().isEmpty());
    }

    public static List<Edge> liveEdges() {
        EDGES.removeIf(edge -> System.currentTimeMillis() >= edge.expiresAt());
        return List.copyOf(EDGES);
    }

    public static List<Beam> renderBeams() {
        var result = new ArrayList<Beam>();
        for (var edge : liveEdges())
            for (var pos : edge.positions()) result.add(new Beam(edge.dimensionId(), pos));
        return result;
    }

    public static float pulseAlpha() {
        double phase = (System.currentTimeMillis() % 1000) / 1000.0 * Math.PI * 2;
        return 0.35f + 0.65f * (0.5f - 0.5f * (float) Math.cos(phase));
    }

    public static float[] rainbowRgb() {
        double phase = (System.currentTimeMillis() % 3000) / 3000.0 * Math.PI * 2;
        return new float[] {(float) (0.5 + 0.5 * Math.cos(phase)),
                (float) (0.5 + 0.5 * Math.cos(phase - Math.PI * 2 / 3)),
                (float) (0.5 + 0.5 * Math.cos(phase + Math.PI * 2 / 3))};
    }
}
