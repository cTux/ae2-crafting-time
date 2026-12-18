package com.ctux.monitor.driver;

import com.ctux.monitor.*;

import appeng.api.stacks.GenericStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

@net.neoforged.fml.common.Mod("ae2issuesmonitor_driver")
public final class MonitorDriver {
    public MonitorDriver() {
        if (!"monitor".equals(System.getProperty("ae2craftingtime.test.scenario"))) return;
        var scenario = new MonitorScenario();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) -> scenario.tick(Minecraft.getInstance()));
    }

    static void daylight(net.minecraft.server.level.ServerLevel level) {
        level.resetWeatherCycle();
    }

    static ItemStack pattern(GenericStack input, GenericStack output) {
        return appeng.api.crafting.PatternDetailsHelper.encodeProcessingPattern(
                java.util.List.of(input), java.util.List.of(output));
    }

    static long window(Minecraft mc) { return mc.getWindow().handle(); }

    static void capture(Minecraft mc, java.nio.file.Path path) throws java.io.IOException {
        net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try (image) { image.writeToFile(path); }
            catch (java.io.IOException error) { throw new IllegalStateException(error); }
        });
    }
}
