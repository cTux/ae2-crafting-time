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

    static void fill(
            ChestTileEntity chest,
            InterfaceTileEntity provider,
            ItemStack cell,
            ItemStack pattern) {
        ((IItemHandlerModifiable) chest.getInternalInventory()).setStackInSlot(1, cell);
        setPattern(provider, 0, pattern);
    }

    static void setPattern(InterfaceTileEntity provider, int slot, ItemStack pattern) {
        ((IItemHandlerModifiable) provider.getInventoryByName("patterns"))
                .setStackInSlot(slot, pattern);
    }
}
