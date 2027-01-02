package com.ctux.monitor;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.screenhandler.v1.ScreenRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.screenhandler.v1.ScreenHandlerRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

public final class MonitorMod implements ModInitializer {
    private static MenuType<MonitorMenu> menu;

    public static MenuType<MonitorMenu> menu() {
        return menu;
    }

    @Override
    public void onInitialize() {
        var loader = FabricLoader.getInstance();
        if (loader.isModLoaded("ae2craftingguide")) {
            ResourceManagerHelper.registerBuiltinResourcePack(
                    new ResourceLocation("ae2issuesmonitor", "guide_recipe"),
                    loader.getModContainer("ae2issuesmonitor").get(),
                    ResourcePackActivationType.ALWAYS_ENABLED);
        }
        var id = new ResourceLocation("ae2issuesmonitor", "monitor");
        var block = Registry.register(Registry.BLOCK, id, new MonitorBlock());
        Registry.register(
                Registry.ITEM,
                id,
                new BlockItem(block, new Item.Properties().tab(CreativeModeTab.TAB_REDSTONE)));
        menu = ScreenHandlerRegistry.registerSimple(id, MonitorMenu::new);
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) Client.register();
    }

    private static final class Client {
        static void register() {
            ScreenRegistry.register(menu, MonitorScreen::new);
        }
    }
}
