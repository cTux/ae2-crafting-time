package com.ctux.monitor;

import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.fml.common.Mod;
import java.util.function.Supplier;

@Mod(MonitorMod.ID)
public final class MonitorMod {
    public static final String ID = "ae2issuesmonitor";
    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final Identifier KEY = Identifier.fromNamespaceAndPath(ID, "monitor");
    private static final Supplier<MonitorBlock> BLOCK = BLOCKS.register("monitor",
            () -> new MonitorBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, KEY))));
    private static final Supplier<BlockEntityType<MonitorEntity>> ENTITY = ENTITIES.register("monitor",
            () -> new BlockEntityType<>(MonitorEntity::new, BLOCK.get()));
    private static final Supplier<MenuType<MonitorMenu>> MENU = MENUS.register("monitor",
            () -> new MenuType<>(MonitorMenu::new, FeatureFlags.VANILLA_SET));

    public MonitorMod(net.neoforged.bus.api.IEventBus bus) {
        org.slf4j.LoggerFactory.getLogger(ID).info("AE2 split bootstrap: {} {}", ID,
                com.ctux.split.monitor.MonitorVersion.VALUE);

        ITEMS.register("monitor", () -> new BlockItem(BLOCK.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, KEY)).useBlockDescriptionPrefix()));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(MonitorHighlightNetwork::register);
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(MonitorMod::markFunctional));
        bus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) ->
                event.registerBlockEntity(appeng.api.AECapabilities.IN_WORLD_GRID_NODE_HOST,
                        ENTITY.get(), (monitor, context) -> monitor));
        bus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(BLOCK.get());
        });
        if (net.neoforged.fml.loading.FMLEnvironment.getDist().isClient()) MonitorClient.register(bus);
    }

    private static void markFunctional() {
        com.ctux.ae2craftingtime.core.GuideChapterRegistry.register(
                new com.ctux.ae2craftingtime.core.GuideChapterRegistry.Chapter(
                        "monitor:issues", 40, ID, "monitor.md", "_uk_ua/monitor.md"));
        com.ctux.ae2craftingtime.core.SplitCapabilities.functional(ID);
    }

    public static MenuType<MonitorMenu> menu() { return MENU.get(); }
    static BlockEntityType<MonitorEntity> entity() { return ENTITY.get(); }
    public static Item item(String output) {
        var id = Identifier.tryParse(output);
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
    }
}

