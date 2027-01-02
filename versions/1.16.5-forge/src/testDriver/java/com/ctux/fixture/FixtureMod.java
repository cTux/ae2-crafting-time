package com.ctux.fixture;

import appeng.tile.misc.InterfaceTileEntity;
import appeng.tile.storage.ChestTileEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import net.minecraftforge.items.IItemHandlerModifiable;

@Mod("ae2ctfixture")
public final class FixtureMod {
    public FixtureMod() {
        if (Boolean.getBoolean("ae2ct.fixture") && FMLEnvironment.dist.isClient()) {
            MinecraftForge.EVENT_BUS.addListener(
                    (TickEvent.ClientTickEvent e) -> {
                        if (e.phase == TickEvent.Phase.END) LiveFixture.Client.tick();
                    });
        }
        if (Boolean.getBoolean("ae2ct.fixture")) {
            MinecraftForge.EVENT_BUS.addListener(
                    (TickEvent.ServerTickEvent e) -> {
                        if (e.phase == TickEvent.Phase.END)
                            LiveFixture.server(ServerLifecycleHooks.getCurrentServer());
                    });
        }
    }

    static void orient(
            net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        var original = level.getBlockState(pos);
        for (var rotation : net.minecraft.world.level.block.Rotation.values()) {
            var rotated = original.rotate(rotation);
            level.setBlockAndUpdate(pos, rotated);
            var handler =
                    level.getBlockEntity(pos)
                            .getCapability(
                                    net.minecraftforge.items.CapabilityItemHandler
                                            .ITEM_HANDLER_CAPABILITY,
                                    net.minecraft.core.Direction.WEST)
                            .orElse(null);
            if (handler != null
                    && net.minecraftforge.items.ItemHandlerHelper.insertItem(
                                    handler,
                                    new ItemStack(net.minecraft.world.item.Items.OAK_LOG),
                                    true)
                            .isEmpty()) {
                System.out.println("FIXTURE sawmill accepts input " + rotated);
                return;
            }
        }
        throw new AssertionError("No sawmill input facing the interface " + original);
    }

    static void optional(
            net.minecraft.server.level.ServerLevel level,
            net.minecraft.core.BlockPos position,
            net.minecraft.server.level.ServerPlayer player,
            boolean verify)
            throws Exception {
        if (!verify) {
            LiveFixture.block(level, position, "advancedperipherals:me_bridge");
            var bridge = level.getBlockEntity(position);
            bridge.getClass()
                    .getMethod("setPlayer", net.minecraft.world.entity.player.Player.class)
                    .invoke(bridge, player);
            return;
        }
        var bridge = level.getBlockEntity(position);
        var field = bridge.getClass().getSuperclass().getDeclaredField("peripheral");
        field.setAccessible(true);
        var peripheral = field.get(bridge);
        for (String method : new String[] {"getCraftingCPUs", "listCraftableItems"}) {
            Object[] result = (Object[]) peripheral.getClass().getMethod(method).invoke(peripheral);
            if (result.length == 0 || result[0] == null)
                throw new AssertionError("Empty ME Bridge result " + method);
        }
        System.out.println("FIXTURE ME Bridge queried network");
        var filter =
                (appeng.util.inv.filter.IAEItemFilter)
                        Class.forName(
                                        "uk.co.hexeption.aeinfinitybooster.util.AccessPointCardFilter")
                                .getConstructor()
                                .newInstance();
        var inventory = new net.minecraftforge.items.ItemStackHandler(1);
        if (!filter.allowInsert(inventory, 0, LiveFixture.item("aeinfinitybooster:infinity_card"))
                || filter.allowInsert(
                        inventory, 0, new ItemStack(net.minecraft.world.item.Items.DIAMOND)))
            throw new AssertionError("Incorrect wireless card filter");
        System.out.println("FIXTURE wireless card filter");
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
        ((IItemHandlerModifiable) chest.getInternalInventory()).setStackInSlot(1, cell);
    }

    static void setPattern(InterfaceTileEntity provider, int slot, ItemStack pattern) {
        ((IItemHandlerModifiable) provider.getInventoryByName("patterns"))
                .setStackInSlot(slot, pattern);
    }
}
