package com.ctux.split.guide;

import appeng.client.guidebook.Guide;
import appeng.client.guidebook.PageAnchor;
import appeng.client.guidebook.screen.GuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

final class GuideClient {
    private static Guide pages;

    static void initialize() {
        pages = Guide.builder(GuideMod.ID, "craftingguide").build();
    }

    static void open() {
        var home = new ResourceLocation(GuideMod.ID, "index.md");
        Minecraft.getInstance().setScreen(GuideScreen.openNew(pages, PageAnchor.page(home)));
    }
}
