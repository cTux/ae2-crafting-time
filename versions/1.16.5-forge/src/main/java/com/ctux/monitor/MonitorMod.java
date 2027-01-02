package com.ctux.monitor;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("ae2issuesmonitor")
public final class MonitorMod {
    private static final java.util.function.Supplier<MenuType<MonitorMenu>> MENU;
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.CONTAINERS, "ae2issuesmonitor");

    static {
        MENU = MENUS.register("monitor", () -> new MenuType<>(MonitorMenu::new));
    }

    public static MenuType<MonitorMenu> menu() {
        return MENU.get();
    }

    public MonitorMod() {
        DeferredRegister<Block> blocks =
                DeferredRegister.create(ForgeRegistries.BLOCKS, "ae2issuesmonitor");
        DeferredRegister<Item> items =
                DeferredRegister.create(ForgeRegistries.ITEMS, "ae2issuesmonitor");
        var block = blocks.register("monitor", MonitorBlock::new);
        items.register(
                "monitor",
                () ->
                        new BlockItem(
                                block.get(),
                                new Item.Properties().tab(CreativeModeTab.TAB_REDSTONE)));
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        blocks.register(bus);
        items.register(bus);
        MENUS.register(bus);
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient())
            bus.addListener(Client::setup);
    }

    private static final class Client {
        static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(
                    () ->
                            net.minecraft.client.gui.screens.MenuScreens.register(
                                    menu(), MonitorScreen::new));
        }
    }
}
