package com.ctux.split.core.driver;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class CoreProjectCellOwner {
    static ItemStack cell(ServerPlayer player) {
        var cell = new ItemStack(CoreDriverPlatform.item("projectcell:emc_storage_cell"));
        cell.getOrCreateTag().putUUID("owner_uuid", player.getUUID());
        return cell;
    }
    private CoreProjectCellOwner() { }
}
