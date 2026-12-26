package com.ctux.monitor;

import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.core.Registry;
import net.fabricmc.api.ModInitializer;
public final class MonitorMod implements ModInitializer {
    public static final String ID = "ae2issuesmonitor";
    private static MenuType<MonitorMenu> type;
    private static BlockEntityType<MonitorEntity> entity;

    @Override public void onInitialize() {
        org.slf4j.LoggerFactory.getLogger(ID).info("AE2 split bootstrap: {} {}", ID,
                com.ctux.split.monitor.MonitorVersion.VALUE);
        var id = new ResourceLocation(ID, "monitor");
        var block = Registry.register(BuiltInRegistries.BLOCK, id, new MonitorBlock(BlockBehaviour.Properties.of()));
        Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, new Item.Properties()));
        net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(block));
        entity = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(MonitorEntity::new, block).build());
        type = Registry.register(BuiltInRegistries.MENU, id, new MenuType<>(MonitorMenu::new, FeatureFlags.VANILLA_SET));
        com.ctux.ae2craftingtime.core.GuideChapterRegistry.register(
                new com.ctux.ae2craftingtime.core.GuideChapterRegistry.Chapter(
                        "monitor:issues", 40, ID, "monitor.md", "_uk_ua/monitor.md"));
        com.ctux.ae2craftingtime.core.SplitCapabilities.functional(ID);
    }

    public static MenuType<MonitorMenu> menu() { return type; }
    static BlockEntityType<MonitorEntity> entity() { return entity; }
    public static Item item(String output) {
        var id = ResourceLocation.tryParse(output);
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
    }
}

