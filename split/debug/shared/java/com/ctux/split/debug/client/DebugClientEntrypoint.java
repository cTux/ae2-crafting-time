package com.ctux.split.debug.client;

import com.ctux.split.core.client.CoreClientSettings;
import com.ctux.split.debug.DebugRuntime;
import net.minecraft.client.Minecraft;

/** Client-only bridge, never referenced from a dedicated-server class. */
public final class DebugClientEntrypoint {
    private DebugClientEntrypoint() { }

    public static void tick() {
        var client = Minecraft.getInstance();
        DebugRuntime.clientTick(client.gameDirectory.toPath(), client.getConnection(),
                CoreClientSettings.local());
        CraftingScreens.observe();
    }

    public static void initialize() {
        CoreClientSettings.activateOwner(DebugRuntime.ID);
    }
}
