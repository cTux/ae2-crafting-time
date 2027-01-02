package com.ctux.backport.debug;

import com.ctux.ae2craftingtime.core.DebugEvent.Side;
import com.ctux.split.debug.SessionLog;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod("ae2craftingdebug")
public final class DebugMod {
    public DebugMod() {
        MinecraftForge.EVENT_BUS.addListener((FMLServerStartedEvent event) -> open(Side.SERVER));
        MinecraftForge.EVENT_BUS.addListener(
                (FMLServerStoppedEvent event) -> SessionLog.close(Side.SERVER));
        if (FMLEnvironment.dist.isClient()) Client.register();
    }

    private static void open(Side side) {
        SessionLog.open(
                side,
                FMLPaths.GAMEDIR.get(),
                id ->
                        ModList.get()
                                .getModContainerById(id)
                                .map(m -> m.getModInfo().getVersion().toString())
                                .orElse(null));
    }

    private static final class Client {
        static void register() {
            MinecraftForge.EVENT_BUS.addListener(
                    (ClientPlayerNetworkEvent.LoggedInEvent event) -> open(Side.CLIENT));
            MinecraftForge.EVENT_BUS.addListener(
                    (ClientPlayerNetworkEvent.LoggedOutEvent event) ->
                            SessionLog.close(Side.CLIENT));
        }
    }
}
