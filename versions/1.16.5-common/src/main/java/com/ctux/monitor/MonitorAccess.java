package com.ctux.monitor;

import net.minecraft.world.item.Item;

final class MonitorAccess {
    private MonitorAccess() {}

    static Item item(int id) {
        return Item.byId(id);
    }
}
