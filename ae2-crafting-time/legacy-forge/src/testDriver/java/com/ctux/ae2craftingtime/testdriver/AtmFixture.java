package com.ctux.ae2craftingtime.testdriver;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.misc.SecurityStationBlockEntity;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.helpers.iface.PatternProviderLogicHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.AutoCraftingMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingCPUMenu;
import appeng.parts.AEBasePart;
import appeng.server.testworld.Plot;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("ae2craftingtime_test_driver")
public final class AtmFixture {
    private BlockPos origin;
    private AEKey mana;
    private AEKey gas;
    private AEKey oxygen;

    public AtmFixture() {
        MinecraftForge.EVENT_BUS.addListener(this::register);
    }

    private void register(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(
                        Commands.literal("ttcfixture")
                                .requires(
                                        source ->
                                                source.getServer().isSingleplayer()
                                                        && source.getServer()
                                                                .getWorldData()
                                                                .getLevelName()
                                                                .equals(AtmPlatform.WORLD)
                                                        && source.getEntity()
                                                                instanceof ServerPlayer player
                                                        && player.isCreative())
                                .then(
                                        Commands.literal("build")
                                                .executes(
                                                        ctx ->
                                                                build(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        false)))
                                .then(
                                        Commands.literal("addons")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "addons")))
                                .then(
                                        Commands.literal("seed")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "seed")))
                                .then(
                                        Commands.literal("bare")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "bare")))
                                .then(
                                        Commands.literal("wireless")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "wireless")))
                                .then(
                                        Commands.literal("requester")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "requester")))
                                .then(
                                        Commands.literal("planks")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "planks")))
                                .then(
                                        Commands.literal("bridge")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "bridge")))
                                .then(
                                        Commands.literal("mana")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "mana")))
                                .then(
                                        Commands.literal("gas")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "gas")))
                                .then(
                                        Commands.literal("returnmana")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "returnmana")))
                                .then(
                                        Commands.literal("oxygen")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "oxygen")))
                                .then(
                                        Commands.literal("returnoxygen")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "returnoxygen")))
                                .then(
                                        Commands.literal("returngas")
                                                .executes(
                                                        ctx ->
                                                                addon(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        "returngas")))
                                .then(
                                        Commands.literal("plan")
                                                .executes(
                                                        ctx ->
                                                                plan(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException(),
                                                                        AEItemKey.of(
                                                                                Items.OAK_PLANKS),
                                                                        64)))
                                .then(
                                        Commands.literal("status")
                                                .executes(
                                                        ctx ->
                                                                status(
                                                                        ctx.getSource()
                                                                                .getPlayerOrException()))));
    }

    private int addon(ServerPlayer player, String action) {
        try {
            if (action.equals("addons")) return build(player, true);
            if (origin == null
                    || !(player.getLevel().getBlockEntity(origin)
                            instanceof CableBusBlockEntity cable)) return 0;
            var terminal = (AEBasePart) cable.getPart(Direction.NORTH);
            var grid = terminal.getActionableNode().getGrid();
            var inventory = grid.getStorageService().getInventory();
            var source = IActionSource.ofPlayer(player);
            if (action.equals("wireless") || action.equals("bare")) {
                var security =
                        (SecurityStationBlockEntity)
                                player.getLevel().getBlockEntity(origin.above());
                var stack = AEItems.WIRELESS_CRAFTING_TERMINAL.stack();
                var item = (WirelessTerminalItem) stack.getItem();
                WirelessTerminalItem.LINKABLE_HANDLER.link(stack, security.getSecurityKey());
                item.injectAEPower(stack, 100000, Actionable.MODULATE);
                String card = "no card";
                if (action.equals("wireless")) {
                    card =
                            ModList.get().isLoaded("aeinfinitybooster")
                                    ? "aeinfinitybooster:infinity_card"
                                    : "ae2insertexportcard:export_card";
                    var upgrade =
                            new ItemStack(
                                    ForgeRegistries.ITEMS.getValue(new ResourceLocation(card)));
                    if (upgrade.isEmpty())
                        throw new IllegalStateException("Unregistered card " + card);
                    if (ModList.get().isLoaded("aeinfinitybooster")) {
                        var access =
                                (appeng.blockentity.networking.WirelessBlockEntity)
                                        player.getLevel().getBlockEntity(origin.above().north());
                        var upgrades = access.getInternalInventory();
                        if (!upgrades.getStackInSlot(0).is(upgrade.getItem())
                                && !upgrades.addItems(upgrade).isEmpty()) return 0;
                    } else if (!item.getUpgrades(stack).addItems(upgrade).isEmpty()) return 0;
                }
                int slot = player.getInventory().getFreeSlot();
                if (slot < 0) return 0;
                player.getInventory().setItem(slot, stack);
                player.inventoryMenu.broadcastChanges();
                AtmPlatform.message(player, "Linked terminal with " + card);
                // WTLib replaces the direct inventory opener. Use the linked item in hand there.
                if (ModList.get().isLoaded("ae2wtlib")) return 1;
                return item.openFromInventory(player, slot) ? 1 : 0;
            }
            if (action.equals("seed")) {
                var count =
                        inventory.insert(
                                AEItemKey.of(Items.OAK_LOG), 1024, Actionable.MODULATE, source);
                AtmPlatform.message(player, "Stored logs " + count);
                return count > 0 ? 1 : 0;
            }
            if (action.equals("requester")) {
                return ModList.get().isLoaded("merequester") ? Requester.open(player, origin) : 0;
            }
            if (action.equals("bridge")) return bridge(player);
            if (action.equals("planks")) {
                long count =
                        inventory.extract(
                                AEItemKey.of(Items.OAK_PLANKS),
                                Long.MAX_VALUE,
                                Actionable.SIMULATE,
                                source);
                boolean idle =
                        grid.getCraftingService().getCpus().stream().noneMatch(cpu -> cpu.isBusy());
                AtmPlatform.message(player, "Stored planks " + count + ", CPU idle " + idle);
                return idle && count >= 64 ? 1 : 0;
            }
            var key = action.endsWith("mana") ? mana : action.endsWith("oxygen") ? oxygen : gas;
            if (key == null) return 0;
            if (!action.startsWith("return")) {
                // Only attach the processing sink after the assembler jobs. Otherwise it accepts
                // their logs.
                var sink = origin.east().below();
                if (player.getLevel().isEmptyBlock(sink))
                    player.getLevel().setBlockAndUpdate(sink, Blocks.CHEST.defaultBlockState());
                return plan(player, key, 1000);
            }
            var cpu =
                    grid.getCraftingService().getCpus().stream()
                            .filter(
                                    c ->
                                            c.isBusy()
                                                    && c.getJobStatus()
                                                            .crafting()
                                                            .what()
                                                            .equals(key))
                            .findFirst()
                            .orElseThrow();
            var count = inventory.insert(key, 1000, Actionable.MODULATE, source);
            AtmPlatform.message(
                    player,
                    "Delivered 1000 "
                            + key.getDisplayName().getString()
                            + ", stored "
                            + count
                            + ", CPU idle "
                            + !cpu.isBusy());
            return cpu.isBusy() ? 0 : 1;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            com.mojang.logging.LogUtils.getLogger().error("Addon fixture failed", failure);
            return 0;
        }
    }

    private static class Requester {
        static int open(ServerPlayer player, BlockPos origin) {
            var requester =
                    (com.almostreliable.merequester.requester.RequesterBlockEntity)
                            player.getLevel().getBlockEntity(origin.south().east());
            var requests = requester.getRequests();
            requests.setStack(0, new GenericStack(AEItemKey.of(Items.OAK_PLANKS), 1));
            requests.get(0).updateAmount(256);
            requests.get(0).updateBatch(64);
            requests.get(0).updateState(true);
            return MenuOpener.open(
                            com.almostreliable.merequester.requester.RequesterMenu.TYPE,
                            player,
                            MenuLocators.forBlockEntity(requester))
                    ? 1
                    : 0;
        }
    }

    private int bridge(ServerPlayer player) throws ReflectiveOperationException {
        var bridge = player.getLevel().getBlockEntity(origin.south().west());
        var computers =
                (Collection<?>) bridge.getClass().getMethod("getConnectedComputers").invoke(bridge);
        if (computers.isEmpty())
            throw new IllegalStateException("ME Bridge has no connected computer");
        var cap =
                (Capability<?>)
                        Class.forName("dan200.computercraft.shared.Capabilities")
                                .getField("CAPABILITY_PERIPHERAL")
                                .get(null);
        var peripheral =
                bridge.getCapability(cap, Direction.UP).orElseThrow(IllegalStateException::new);
        var arguments =
                Class.forName("dan200.computercraft.api.lua.ObjectArguments")
                        .getConstructor(List.class)
                        .newInstance(List.of(Map.of("name", "minecraft:oak_planks", "count", 64)));
        var result =
                peripheral
                        .getClass()
                        .getMethod(
                                "craftItem",
                                Class.forName(
                                        "dan200.computercraft.api.peripheral.IComputerAccess"),
                                Class.forName("dan200.computercraft.api.lua.IArguments"))
                        .invoke(peripheral, computers.iterator().next(), arguments);
        var values = (Object[]) result.getClass().getMethod("getResult").invoke(result);
        AtmPlatform.message(player, "ME Bridge " + Arrays.toString(values));
        return 1;
    }

    private static AEKey gas(String name) throws ReflectiveOperationException {
        var chemical =
                Class.forName("mekanism.common.registries.MekanismGases").getField(name).get(null);
        var stack =
                Class.forName("mekanism.api.chemical.gas.GasStack")
                        .getConstructor(
                                Class.forName("mekanism.api.providers.IGasProvider"), long.class)
                        .newInstance(chemical, 1000L);
        return (AEKey)
                Class.forName("me.ramidzkh.mekae2.ae2.MekanismKey")
                        .getMethod("of", Class.forName("mekanism.api.chemical.ChemicalStack"))
                        .invoke(null, stack);
    }

    private int build(ServerPlayer player, boolean addons) {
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
        boolean pack = addons && ModList.get().isLoaded("megacells");
        plot.cable("0 0 0").part(Direction.NORTH, AEParts.TERMINAL);
        if (pack) {
            plot.block("-1 0 0", block("megacells:1m_crafting_storage"));
            plot.blockEntity(
                    "0 0 1",
                    AEBlocks.DRIVE,
                    drive ->
                            drive.getInternalInventory()
                                    .addItems(
                                            new ItemStack(
                                                    ForgeRegistries.ITEMS.getValue(
                                                            new ResourceLocation(
                                                                    "ae2things:disk_drive_64k")))));
        } else {
            plot.block("-1 0 0", AEBlocks.CRAFTING_STORAGE_64K);
            plot.drive(new BlockPos(0, 0, 1)).addItemCell64k().add(Items.OAK_LOG, 1024);
        }
        boolean bridge =
                addons
                        && ModList.get().isLoaded("advancedperipherals")
                        && ModList.get().isLoaded("computercraft");
        if (bridge) {
            plot.block("-1 0 1", block("advancedperipherals:me_bridge"));
            plot.block("-1 1 1", block("computercraft:computer_advanced"));
        }
        if (addons) {
            plot.block("0 1 0", AEBlocks.SECURITY_STATION);
            plot.block("0 1 -1", AEBlocks.WIRELESS_ACCESS_POINT);
        }
        if (addons && ModList.get().isLoaded("merequester"))
            plot.block("1 0 1", block("merequester:requester"));
        if (addons && !pack && ModList.get().isLoaded("expatternprovider"))
            plot.block("1 0 0", block("expatternprovider:ex_pattern_provider"));
        else plot.block("1 0 0", AEBlocks.PATTERN_PROVIDER);
        plot.block("2 0 0", AEBlocks.MOLECULAR_ASSEMBLER);
        plot.build(level, player, pos);
        var patterns =
                ((PatternProviderLogicHost) level.getBlockEntity(pos.east()))
                        .getLogic()
                        .getPatternInv();
        patterns.addItems(pattern);
        mana = gas = oxygen = null;
        if (addons) {
            try {
                if (ModList.get().isLoaded("appbot"))
                    mana = (AEKey) Class.forName("appbot.ae2.ManaKey").getField("KEY").get(null);
                if (ModList.get().isLoaded("appmek")) {
                    gas = gas("HYDROGEN");
                    oxygen = gas("OXYGEN");
                }
                for (var key : new AEKey[] {mana, gas, oxygen}) {
                    if (key == null) continue;
                    patterns.addItems(
                            PatternDetailsHelper.encodeProcessingPattern(
                                    new GenericStack[] {
                                        new GenericStack(AEItemKey.of(Items.OAK_LOG), 1)
                                    },
                                    new GenericStack[] {new GenericStack(key, 1000)}));
                }
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException(failure);
            }
        }
        if (bridge) {
            try {
                var pc = level.getBlockEntity(pos.south().west().above());
                var computer = pc.getClass().getMethod("createServerComputer").invoke(pc);
                computer.getClass().getMethod("turnOn").invoke(computer);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException(failure);
            }
        }
        origin = pos;
        return 1;
    }

    private static net.minecraft.world.level.block.Block block(String id) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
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
