package com.ctux.ae2craftingtime.mc1201;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod.EventBusSubscriber(
        modid = TimeModIds.ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class Ae2CraftingTimeClient {
    // Forge 47.1.3 has no loading context injection. Switch to injection when the minimum supports
    // it.
    @SuppressWarnings("removal")
    public static void registerConfigScreen() {
        ModLoadingContext.get()
                .registerExtensionPoint(
                        ConfigScreenHandler.ConfigScreenFactory.class,
                        () ->
                                new ConfigScreenHandler.ConfigScreenFactory(
                                        (minecraft, parent) ->
                                                ClientOptionsRuntime.configure(parent)));
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        ClientOptionsRuntime.initialize(FMLPaths.CONFIGDIR.get());
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        TimeIntegrationLog.required(
                "key-registration", () -> event.register(TtcDetailsKeyMapping.showDetails()));
    }

    private Ae2CraftingTimeClient() {}
}
