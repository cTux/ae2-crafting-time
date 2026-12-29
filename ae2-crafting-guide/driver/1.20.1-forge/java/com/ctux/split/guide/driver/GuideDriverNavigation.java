package com.ctux.split.guide.driver;

import guideme.Guide;
import guideme.internal.screen.GuideScreen;
import guideme.internal.screen.GuideSearchScreen;
import guideme.internal.GuideMEClient;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

/** Loaded only after the client has confirmed that Guide is installed. */
public final class GuideDriverNavigation {
    public static boolean searchSupported() { return true; }
    public static boolean hasPage(Screen screen, String path) {
        return ((GuideScreen) screen).getGuide().pageExists(java.util.Objects.requireNonNull(ResourceLocation.tryBuild("ae2craftingtime", path)));
    }
    public static void navigate(Screen screen, String path) {
        ((GuideScreen) screen).navigateTo(java.util.Objects.requireNonNull(ResourceLocation.tryBuild("ae2craftingtime", path)));
    }
    public static String currentPage(Screen screen) {
        return ((GuideScreen) screen).getCurrentPageId().toString();
    }
    public static boolean clickCollectionLink(Screen screen) { return false; }
    public static Screen search(Screen screen, String query) {
        return GuideSearchScreen.open((Guide) ((GuideScreen) screen).getGuide(), query);
    }
    public static boolean timeSearchVisible(Screen screen, String query) {
        return GuideMEClient.instance().getSearch().searchGuide(query,
                (Guide) ((GuideScreen) screen).getGuide()).stream()
                .anyMatch(result -> result.pageId().toString()
                        .equals("ae2craftingtime:features/crafting-suspension.md"));
    }
}
