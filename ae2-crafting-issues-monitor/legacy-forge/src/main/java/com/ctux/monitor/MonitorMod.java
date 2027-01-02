package com.ctux.monitor;

import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod(MonitorMod.ID)
public final class MonitorMod {
    public static final String ID = "ae2issuesmonitor";
    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registry.BLOCK_ENTITY_TYPE_REGISTRY, ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registry.MENU_REGISTRY, ID);

    private static final Supplier<MonitorBlock> BLOCK =
            BLOCKS.register(
                    "monitor",
                    () ->
                            new MonitorBlock(
                                    BlockBehaviour.Properties.of(
                                            net.minecraft.world.level.material.Material.METAL)));
    private static final Supplier<BlockEntityType<MonitorEntity>> ENTITY =
            ENTITIES.register(
                    "monitor",
                    () -> BlockEntityType.Builder.of(MonitorEntity::new, BLOCK.get()).build(null));
    private static final Supplier<MenuType<MonitorMenu>> MENU =
            MENUS.register("monitor", () -> new MenuType<>(MonitorMenu::new));

    public MonitorMod() {
        var bus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(
                "monitor",
                () ->
                        new BlockItem(
                                BLOCK.get(),
                                new Item.Properties().tab(CreativeModeTab.TAB_REDSTONE)));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        MonitorHighlightNetwork.register();
        bus.addListener(
                (net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                        event.enqueueWork(MonitorMod::markFunctional));
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient())
            MonitorClient.register(bus);
    }

    private static void markFunctional() {
        com.ctux.ae2craftingtime.core.GuideChapterRegistry.register(
                new com.ctux.ae2craftingtime.core.GuideChapterRegistry.Chapter(
                        "monitor:issues", 40, ID, "monitor.md", "_uk_ua/monitor.md"));
        com.ctux.ae2craftingtime.core.SplitCapabilities.functional(ID);
    }

    public static MenuType<MonitorMenu> menu() {
        return MENU.get();
    }

    static BlockEntityType<MonitorEntity> entity() {
        return ENTITY.get();
    }

    public static Item item(String output) {
        var id = ResourceLocation.tryParse(output);
        return id == null ? Items.AIR : ForgeRegistries.ITEMS.getValue(id);
    }
}
