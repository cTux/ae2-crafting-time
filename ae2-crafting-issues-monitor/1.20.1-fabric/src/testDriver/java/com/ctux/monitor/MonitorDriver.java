package com.ctux.monitor.driver;

import com.ctux.monitor.*;

import appeng.api.stacks.GenericStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;


public final class MonitorDriver implements net.fabricmc.api.ClientModInitializer {
    public void onInitializeClient() {
        if (!"monitor".equals(System.getProperty("ae2craftingtime.test.scenario"))) return;
        var scenario = new MonitorScenario();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(scenario::tick);
    }

    static void daylight(net.minecraft.server.level.ServerLevel level) {
        level.setDayTime(6000);
    }

    static ItemStack pattern(GenericStack input, GenericStack output) {
        return appeng.api.crafting.PatternDetailsHelper.encodeProcessingPattern(
                new GenericStack[] {input}, new GenericStack[] {output});
    }

    static long window(Minecraft mc) { return mc.getWindow().getWindow(); }

    static void capture(Minecraft mc, java.nio.file.Path path) throws java.io.IOException {
        try (var image = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(path);
        }
    }
}
