package com.ctux.split.core.client;

import com.ctux.split.core.net.CoreSettingsNeoNetwork;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Loaded from the NeoForge Core bootstrap only on a physical client. */
public final class NeoClientEntrypoint {
    public static void initialize(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (minecraft, parent) -> CoreClientSettings.configure(parent));
        CoreClientSettings.initialize(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get(),
                CoreSettingsNeoNetwork::send, CoreSettingsNeoNetwork::canSend);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) ->
                CoreClientSettings.tick());
    }
    private NeoClientEntrypoint() { }
}
