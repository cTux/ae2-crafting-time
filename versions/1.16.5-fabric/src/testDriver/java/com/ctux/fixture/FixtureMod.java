package com.ctux.fixture;

import appeng.tile.misc.InterfaceTileEntity;
import appeng.tile.storage.ChestTileEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.item.ItemStack;

public final class FixtureMod implements ClientModInitializer, ModInitializer {
    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("ae2ct.fixture")) return;
        ClientTickEvents.END_CLIENT_TICK.register(client -> LiveFixture.Client.tick());
    }

    @Override
    public void onInitialize() {
        if (!Boolean.getBoolean("ae2ct.fixture")) return;
        ServerTickEvents.END_SERVER_TICK.register(LiveFixture::server);
    }

    static void fill(
            ChestTileEntity chest,
            InterfaceTileEntity provider,
            ItemStack cell,
            ItemStack pattern) {
        chest.getInternalInventory().forceSetInvStack(1, cell);
        setPattern(provider, 0, pattern);
    }

    static void setPattern(InterfaceTileEntity provider, int slot, ItemStack pattern) {
        provider.getInventoryByName("patterns").forceSetInvStack(slot, pattern);
    }
}
