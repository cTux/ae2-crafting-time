package com.ctux.ae2craftingtime.testdriver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;

final class SmokeTerrain {
    private SmokeTerrain() {}

    // Called on the integrated server thread, before the first scenario can place a grid.
    static void capture(MinecraftServer server, Path world) {
        try {
            Files.delete(world.resolve(".capture-terrain"));
            server.overworld().getChunkSource().save(true);
            var region =
                    world.resolve(
                            DriverPlatform.TARGET.equals("26.1.2-neoforge")
                                    ? "dimensions/minecraft/overworld/region"
                                    : "region");
            var snapshot = Files.createDirectory(world.resolve(".terrain-pending"));
            try (var files = Files.list(region)) {
                for (var file : files.toList()) {
                    Files.copy(file, snapshot.resolve(file.getFileName()));
                }
            }
            Files.move(snapshot, world.resolve(".terrain-ready"));
        } catch (IOException error) {
            System.err.println("Skipping terrain cache publication: " + error);
        }
    }
}
