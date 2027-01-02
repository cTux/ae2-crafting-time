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

    static void orient(
            net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        throw new AssertionError("Precision sawmill requires Forge");
    }

    static void optional(
            net.minecraft.server.level.ServerLevel level,
            net.minecraft.core.BlockPos position,
            net.minecraft.server.level.ServerPlayer player,
            boolean verify)
            throws Exception {
        if (!verify) return;
        var wireless = LiveFixture.item("ae2wtlib:wireless_crafting_terminal");
        var booster = LiveFixture.item("ae2wtlib:infinity_booster_card");
        var handler = wireless.getItem();
        handler.getClass()
                .getMethod("setBoosterCard", ItemStack.class, ItemStack.class)
                .invoke(handler, wireless, booster);
        var saved = wireless.copy();
        var card =
                (ItemStack)
                        handler.getClass()
                                .getMethod("getBoosterCard", ItemStack.class)
                                .invoke(handler, saved);
        if (card.getItem() != booster.getItem())
            throw new AssertionError("Wireless booster did not persist");
        System.out.println("FIXTURE saved wireless booster");
    }

    static void fill(
            ChestTileEntity chest,
            InterfaceTileEntity provider,
            ItemStack cell,
            ItemStack pattern) {
        cell(chest, cell);
        setPattern(provider, 0, pattern);
    }

    static void cell(ChestTileEntity chest, ItemStack cell) {
        chest.getInternalInventory().forceSetInvStack(1, cell);
    }

    static void setPattern(InterfaceTileEntity provider, int slot, ItemStack pattern) {
        provider.getInventoryByName("patterns").forceSetInvStack(slot, pattern);
    }
}
