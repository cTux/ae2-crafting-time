package com.ctux.split.core.client;

import com.ctux.split.core.net.CoreSettingsForgeNetwork;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModLoadingContext;

/** Invoked only on the physical client by Core's bootstrap. */
@SuppressWarnings("removal")
public final class ForgeClientEntrypoint {
    public static void initialize() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (minecraft, parent) -> CoreClientSettings.configure(parent)));
        CoreClientSettings.initialize(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get(),
                CoreSettingsForgeNetwork::send, CoreSettingsForgeNetwork::canSend);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) CoreClientSettings.tick();
        });
    }
    private ForgeClientEntrypoint() { }
}
