package com.ctux.monitor;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IManagedGridNode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

final class MonitorAccess {
    static Item item(int id) {
        return Item.byId(id);
    }

    static int id(Item item) {
        return Item.getId(item);
    }

    static Level level(Player player) {
        return player.level;
    }

    static boolean allowed(IGrid grid, Player player) {
        return grid.getSecurityService()
                .hasPermission(player, appeng.api.config.SecurityPermissions.CRAFT);
    }

    static IManagedGridNode createNode(MonitorHost host) {
        return GridHelper.createManagedNode(
                host,
                new appeng.api.networking.IGridNodeListener<MonitorHost>() {
                    @Override
                    public void onSaveChanges(
                            MonitorHost owner, appeng.api.networking.IGridNode node) {
                        owner.setChanged();
                    }

                    @Override
                    public void onSecurityBreak(
                            MonitorHost owner, appeng.api.networking.IGridNode node) {
                        owner.getLevel().destroyBlock(owner.getBlockPos(), true);
                    }
                });
    }
}
