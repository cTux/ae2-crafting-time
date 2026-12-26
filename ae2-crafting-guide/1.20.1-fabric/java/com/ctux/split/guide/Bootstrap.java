package com.ctux.split.guide;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import org.slf4j.LoggerFactory;

public final class Bootstrap implements ModInitializer {
    @Override
    public void onInitialize() {
        LoggerFactory.getLogger("ae2craftingguide").info(
                "AE2 split bootstrap: ae2craftingguide {}", GuideVersion.VALUE);
        UseItemCallback.EVENT.register(CraftingTimeGuideBook::use);
    }
}
