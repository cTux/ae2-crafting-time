package com.ctux.monitor.driver;

import com.ctux.monitor.*;

import appeng.api.stacks.GenericStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

@net.minecraftforge.fml.common.Mod("ae2issuesmonitor_driver")
public final class MonitorDriver {
    public MonitorDriver() {
        if (!"monitor".equals(System.getProperty("ae2craftingtime.test.scenario"))) return;
        var scenario = new MonitorScenario();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.RenderTickEvent event) -> {
            if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) scenario.tick(Minecraft.getInstance());
        });
    }

    static com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData savedData(net.minecraft.server.level.ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData::load,
                com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData::new,
                com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData.FILE_ID);
    }

    static ItemStack guide() {
        var stack = new ItemStack(MonitorMod.item("guideme:guide"));
        stack.getOrCreateTag().putString("guideId", "ae2craftingtime:guide");
        return stack;
    }

    static boolean guideValid(ItemStack stack) {
        var expected = guide();
        return stack.is(expected.getItem()) && java.util.Objects.equals(stack.getTag(), expected.getTag());
    }

    static String guideIdentity(ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " "
                + (stack.getTag() == null ? "" : stack.getTag());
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
