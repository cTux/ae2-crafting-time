package com.ctux.ae2craftingtime.testdriver;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.helpers.iface.PatternProviderLogicHost;
import appeng.menu.AutoCraftingMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingCPUMenu;
import appeng.parts.AEBasePart;
import appeng.server.testworld.Plot;
import java.util.Arrays;
import net.fabricmc.api.ModInitializer;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;

public final class FabricFixture implements ModInitializer {
    private BlockPos origin;

    @Override
    public void onInitialize() {
        FabricCommands.register(this::register);
    }

    private void register(CommandDispatcher<CommandSourceStack> dispatcher) {
                        dispatcher.register(
                                Commands.literal("ttcfixture")
                                        .requires(
                                                source ->
                                                        source.getServer().isSingleplayer()
                                                                && source.getServer()
                                                                        .getWorldData()
                                                                        .getLevelName()
                                                                        .equals(FabricCommands.WORLD)
                                                                && source.getEntity()
                                                                        instanceof
                                                                        ServerPlayer player
                                                                && player.isCreative())
                                        .then(
                                                Commands.literal("build")
                                                        .executes(
                                                                ctx ->
                                                                        build(
                                                                                ctx.getSource()
                                                                                        .getPlayerOrException())))
                                        .then(
                                                Commands.literal("plan")
                                                        .executes(
                                                                ctx ->
                                                                        plan(
                                                                                ctx.getSource()
                                                                                        .getPlayerOrException(),
                                                                                AEItemKey.of(
                                                                                        Items
                                                                                                .OAK_PLANKS),
                                                                                64)))
                                        .then(
                                                Commands.literal("status")
                                                        .executes(
                                                                ctx ->
                                                                        status(
                                                                                ctx.getSource()
                                                                                        .getPlayerOrException()))));
    }

    private int build(ServerPlayer player) {
        var level = player.getLevel();
        var pos = player.blockPosition().offset(0, 1, 2);
        if (!BlockPos.betweenClosedStream(pos.offset(-1, -1, -1), pos.offset(2, 2, 1))
                .allMatch(level::isEmptyBlock)) return 0;
        var inputs = new ItemStack[9];
        Arrays.fill(inputs, ItemStack.EMPTY);
        inputs[0] = new ItemStack(Items.OAK_LOG);
        var inventory = new CraftingContainer(new AutoCraftingMenu(), 3, 3);
        inventory.setItem(0, inputs[0]);
        var recipe =
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, inventory, level)
                        .orElseThrow();
        var pattern =
                PatternDetailsHelper.encodeCraftingPattern(
                        recipe, inputs, recipe.assemble(inventory), false, false);
        var plot = new Plot(new ResourceLocation("ae2craftingtime", "planks"));
        plot.creativeEnergyCell("0 -1 0");
        plot.cable("0 0 0").part(Direction.NORTH, AEParts.TERMINAL);
        plot.block("-1 0 0", AEBlocks.CRAFTING_STORAGE_64K);
        plot.drive(new BlockPos(0, 0, 1)).addItemCell64k().add(Items.OAK_LOG, 1024);
        plot.block("1 0 0", AEBlocks.PATTERN_PROVIDER);
        plot.block("2 0 0", AEBlocks.MOLECULAR_ASSEMBLER);
        plot.build(level, player, pos);
        var patterns =
                ((PatternProviderLogicHost) level.getBlockEntity(pos.east()))
                        .getLogic()
                        .getPatternInv();
        patterns.addItems(pattern);
        origin = pos;
        return 1;
    }

    private int plan(ServerPlayer player, AEKey output, int amount) {
        if (origin == null
                || !(player.getLevel().getBlockEntity(origin) instanceof CableBusBlockEntity cable))
            return 0;
        var terminal = (AEBasePart) cable.getPart(Direction.NORTH);
        MenuOpener.open(CraftConfirmMenu.TYPE, player, MenuLocators.forPart(terminal));
        return player.containerMenu instanceof CraftConfirmMenu menu
                        && menu.planJob(output, amount, CalculationStrategy.REPORT_MISSING_ITEMS)
                ? 1
                : 0;
    }

    private int status(ServerPlayer player) {
        if (origin == null) return 0;
        var cpu = player.getLevel().getBlockEntity(origin.west());
        return cpu != null
                        && MenuOpener.open(
                                CraftingCPUMenu.TYPE, player, MenuLocators.forBlockEntity(cpu))
                ? 1
                : 0;
    }
}
