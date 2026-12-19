package com.ctux.split.core.driver;

import com.gmr.projectcell.ProjectCell;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class CoreProjectCellOwner {
    static ItemStack cell(ServerPlayer player) {
        var cell = new ItemStack(ProjectCell.EMC_STORAGE_CELL.get());
        cell.set(ProjectCell.OWNER_UUID.get(), player.getUUID());
        return cell;
    }
    private CoreProjectCellOwner() { }
}
