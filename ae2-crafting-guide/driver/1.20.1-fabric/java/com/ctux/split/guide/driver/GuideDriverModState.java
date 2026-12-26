package com.ctux.split.guide.driver;

final class GuideDriverModState {
    static boolean loaded(String id) { return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(id); }
    static boolean fabric() { return true; }
}
