package com.ctux.ae2craftingtime.mc1201;

import appeng.api.networking.IGrid;
import com.ctux.ae2craftingtime.core.TrackedWorldClock;
import java.util.OptionalLong;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Resolves a legacy addon CPU's world once, then samples it while its server is active. */
public final class AddonCpuWorldClock {
    private final TrackedWorldClock<ServerLevel> clock = new TrackedWorldClock<>();

    public void bind(IGrid grid) {
        try {
            var world = grid == null || grid.getPivot() == null ? null
                    : (ServerLevel) grid.getPivot().getLevel();
            clock.bind(world, world == null ? null : world.getServer());
        } catch (RuntimeException ignored) {
            clock.clear();
        }
    }

    public OptionalLong now() {
        return clock.now(ProfilerBridge.recoveryServer(), ServerLevel::getGameTime);
    }

    public MinecraftServer server() {
        return now().isPresent() ? ProfilerBridge.recoveryServer() : null;
    }

    public void clear() { clock.clear(); }
}
