package com.ctux.split.debug.client;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.crafting.CraftAmountScreen;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.client.gui.me.crafting.CraftingCPUScreen;
import appeng.client.gui.me.crafting.CraftingStatusScreen;
import appeng.menu.me.crafting.CraftAmountMenu;
import com.ctux.split.debug.CraftingTrail;
import com.ctux.split.debug.CraftingTrail.Screen;
import com.ctux.split.debug.DebugRuntime;
import net.minecraft.client.Minecraft;

/** Only allowlisted screen categories and registry IDs cross into diagnostics. */
public final class CraftingScreens {
    private static Object previous;
    private static CraftingTrail session;

    private CraftingScreens() { }

    public static void observe() {
        var trail = DebugRuntime.clientTrail();
        if (session != trail) {
            previous = null;
            session = trail;
        }
        if (trail == null) return;
        var screen = Minecraft.getInstance().screen;
        if (screen != previous) {
            previous = screen;
            trail.change(category(screen));
        }
        if (screen instanceof CraftAmountScreen amount) {
            trail.select(item(amount.getMenu()));
        }
    }

    public static String item(CraftAmountMenu menu) {
        try {
            var stack = menu.getWhatToCraft();
            return stack == null ? null : stack.what().getId().toString();
        } catch (RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    private static Screen category(Object screen) {
        if (screen == null) return null;
        if (screen instanceof CraftAmountScreen) return Screen.AMOUNT;
        if (screen instanceof CraftConfirmScreen) return Screen.CONFIRMATION;
        if (screen instanceof CraftingStatusScreen) return Screen.STATUS;
        if (screen instanceof CraftingCPUScreen) return Screen.CPU;
        if (screen instanceof MEStorageScreen) return Screen.TERMINAL;
        return Screen.OTHER;
    }
}
