package com.ctux.monitor;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Material;

public final class MonitorMod implements ModInitializer {
    public static final String ID = "ae2issuesmonitor";
    private static MenuType<MonitorMenu> type;
    private static BlockEntityType<MonitorEntity> entity;

    @Override
    public void onInitialize() {
        var id = new ResourceLocation(ID, "monitor");
        var block =
                Registry.register(
                        Registry.BLOCK,
                        id,
                        new MonitorBlock(BlockBehaviour.Properties.of(Material.METAL)));
        Registry.register(
                Registry.ITEM,
                id,
                new BlockItem(block, new Item.Properties().tab(CreativeModeTab.TAB_REDSTONE)));
        entity =
                Registry.register(
                        Registry.BLOCK_ENTITY_TYPE,
                        id,
                        net.fabricmc.fabric.api.object.builder.v1.block.entity
                                .FabricBlockEntityTypeBuilder.create(MonitorEntity::new, block)
                                .build());
        type = Registry.register(Registry.MENU, id, new MenuType<>(MonitorMenu::new));
        com.ctux.ae2craftingtime.core.GuideChapterRegistry.register(
                new com.ctux.ae2craftingtime.core.GuideChapterRegistry.Chapter(
                        "monitor:issues", 40, ID, "monitor.md", "_uk_ua/monitor.md"));
        com.ctux.ae2craftingtime.core.SplitCapabilities.functional(ID);
    }

    public static MenuType<MonitorMenu> menu() {
        return type;
    }

    static BlockEntityType<MonitorEntity> entity() {
        return entity;
    }

    public static Item item(String output) {
        var id = ResourceLocation.tryParse(output);
        return id == null ? Items.AIR : Registry.ITEM.get(id);
    }
}
