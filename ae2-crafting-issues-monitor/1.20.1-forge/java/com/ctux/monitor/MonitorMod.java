package com.ctux.monitor;

import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.common.Mod;
import java.util.function.Supplier;

@Mod(MonitorMod.ID)
public final class MonitorMod {
    public static final String ID = "ae2issuesmonitor";
    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);

    private static final Supplier<MonitorBlock> BLOCK = BLOCKS.register("monitor",
            () -> new MonitorBlock(BlockBehaviour.Properties.of()));
    private static final Supplier<BlockEntityType<MonitorEntity>> ENTITY = ENTITIES.register("monitor",
            () -> BlockEntityType.Builder.of(MonitorEntity::new, BLOCK.get()).build(null));
    private static final Supplier<MenuType<MonitorMenu>> MENU = MENUS.register("monitor",
            () -> new MenuType<>(MonitorMenu::new, FeatureFlags.VANILLA_SET));

    // Forge 47.1.3 has no loading context injection. Switch to injection when the minimum supports it.
    @SuppressWarnings("removal")
    public MonitorMod() {
        org.slf4j.LoggerFactory.getLogger(ID).info("AE2 split bootstrap: {} {}", ID,
                com.ctux.split.monitor.MonitorVersion.VALUE);
        var bus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register("monitor", () -> new BlockItem(BLOCK.get(), new Item.Properties()));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        MonitorHighlightNetwork.register();
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(MonitorMod::markFunctional));
        bus.addListener((net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(BLOCK.get());
        });
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) MonitorClient.register(bus);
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
        var id = ResourceLocation.tryParse(output);
        return id == null ? Items.AIR : ForgeRegistries.ITEMS.getValue(id);
    }
}

