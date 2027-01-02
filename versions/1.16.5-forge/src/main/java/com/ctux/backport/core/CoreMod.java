package com.ctux.backport.core;

import net.minecraftforge.fml.common.Mod;

@Mod("ae2craftingcore")
public final class CoreMod {
    public CoreMod() {
        Settings.initialize(
                net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get(),
                net.minecraftforge.fml.ModList.get().isLoaded("ae2craftingtime"));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.fml.event.server.FMLServerAboutToStartEvent event) ->
                        Settings.start(event.getServer()));
    }
}
