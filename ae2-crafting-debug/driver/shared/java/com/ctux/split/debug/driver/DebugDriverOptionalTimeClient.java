package com.ctux.split.debug.driver;

import com.ctux.ae2craftingtime.core.ProfileKey;
import com.ctux.ae2craftingtime.mc1201.ClientStatsRequests;
import net.minecraft.client.Minecraft;

/** Loaded only for a graph with Time installed on the client. */
final class DebugDriverOptionalTimeClient {
    static boolean tick(Minecraft client, int connectedTicks) {
        boolean shown = client.screen != null && client.player.containerMenu instanceof
                appeng.menu.me.crafting.CraftingCPUMenu;
        if (shown && connectedTicks % 10 == 0)
            ClientStatsRequests.request(new ProfileKey("minecraft:smooth_stone"));
        return shown;
    }
    static boolean hasSnapshot() {
        return com.ctux.ae2craftingtime.mc1201.ClientStats.CACHE.get(
                new ProfileKey("minecraft:smooth_stone")).isPresent();
    }
    static boolean requestLocate() {
        return com.ctux.ae2craftingtime.mc1201.ProviderLocateClick.requestLocate("minecraft:smooth_stone");
    }
    private DebugDriverOptionalTimeClient() { }
}
