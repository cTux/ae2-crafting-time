package com.ctux.split.monitor.driver;

import appeng.client.guidebook.screen.GuideScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

/** AE2 15.1.0 has contents navigation but no search screen. */
public final class MonitorDriverGuideProbe {
    public static boolean searchSupported() { return false; }
    public static boolean hasPage(Screen screen, String path) {
        return ((GuideScreen) screen).getGuide().pageExists(new ResourceLocation("ae2craftingtime", path));
    }
    public static void navigate(Screen screen, String path) {
        ((GuideScreen) screen).navigateTo(new ResourceLocation("ae2craftingtime", path));
    }
    public static String currentPage(Screen screen) {
        return ((GuideScreen) screen).getCurrentPageId().toString();
    }
    /** Click the rendered first index link through the real GuideScreen mouse path. */
    public static boolean clickCollectionLink(Screen screen) throws ReflectiveOperationException {
        var guide = (GuideScreen) screen;
        // Stay inside the rendered document, excluding history and contents controls.
        var boundsMethod = GuideScreen.class.getDeclaredMethod("getDocumentRect");
        boundsMethod.setAccessible(true);
        var bounds = (appeng.client.guidebook.document.LytRect) boundsMethod.invoke(guide);
        for (int y = bounds.y() + 1; y < bounds.bottom(); y += 3) {
            for (int x = bounds.x() + 1; x < bounds.right(); x += 3) {
                guide.mouseMoved(x, y);
                guide.mouseClicked(x, y, 0);
                guide.mouseReleased(x, y, 0);
                if ("ae2craftingtime:core-collection.md".equals(currentPage(screen))) return true;
                if (!"ae2craftingtime:index.md".equals(currentPage(screen)))
                    throw new IllegalStateException("Fabric index click opened " + currentPage(screen));
            }
        }
        return false;
    }
    public static Screen search(Screen screen, String query) {
        throw new UnsupportedOperationException("AE2 15.1.0 Fabric guide has no search UI");
    }
    public static boolean monitorSearchVisible(Screen screen, String query) { return false; }
}

