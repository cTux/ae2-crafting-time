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

    static com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData savedData(net.minecraft.server.level.ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData::load,
                com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData::new,
                com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData.FILE_ID);
    }

    static ItemStack guide() {
        var stack = new ItemStack(net.minecraft.world.item.Items.BOOK);
        com.ctux.ae2craftingtime.mc1201.CraftingTimeGuideBook.markRecipeResult(
                new net.minecraft.resources.ResourceLocation("ae2craftingtime", "guide_book"), stack);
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
