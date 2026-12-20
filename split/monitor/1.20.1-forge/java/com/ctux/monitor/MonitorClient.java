package com.ctux.monitor;

final class MonitorClient {
    static void register(net.minecraftforge.eventbus.api.IEventBus bus) {
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) ->
                event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(MonitorMod.menu(), MonitorScreen::new)));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END &&
                            net.minecraft.client.Minecraft.getInstance().level == null)
                        MonitorHighlightClient.clear();
                });
    }
}
