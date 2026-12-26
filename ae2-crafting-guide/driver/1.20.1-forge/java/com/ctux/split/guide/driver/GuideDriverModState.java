package com.ctux.split.guide.driver;

final class GuideDriverModState {
    static boolean loaded(String id) { return net.minecraftforge.fml.ModList.get().isLoaded(id); }
    static boolean fabric() { return false; }
}
