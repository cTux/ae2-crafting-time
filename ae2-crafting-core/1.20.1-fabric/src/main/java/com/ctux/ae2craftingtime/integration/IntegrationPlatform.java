package com.ctux.ae2craftingtime.integration;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

/** Early loader metadata only; never accesses the late runtime ModList. */
public final class IntegrationPlatform {
    private IntegrationPlatform() {}

    public static final boolean REMAP_MINECRAFT = true;
    public static final String TARGET = "1.20.1-fabric";

    public static boolean isClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    public static String version(String modId) {
        return FabricLoader.getInstance()
                .getModContainer(modId)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
                .orElse(null);
    }
}
