package com.ctux.split.debug.driver;

import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftingCPUMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Opens the actual AE2 CPU status menu so Time's normal client request path can run. */
final class DebugDriverOptionalTime {
    static void open(ServerPlayer player, BlockPos terminal) {
        if (player == null || terminal == null ||
                !(player.level().getBlockEntity(terminal.west(2)) instanceof CraftingBlockEntity host))
            throw new IllegalStateException("Native Time status host is unavailable");
        MenuOpener.open(CraftingCPUMenu.TYPE, player, MenuLocators.forBlockEntity(host));
        if (!(player.containerMenu instanceof CraftingCPUMenu))
            throw new IllegalStateException("Native Time status menu did not open");
    }
    private DebugDriverOptionalTime() { }
}
