package com.ctux.fixture;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.AEPartLocation;
import appeng.core.Api;
import appeng.items.misc.EncodedPatternItem;
import appeng.me.helpers.PlayerSource;
import appeng.tile.misc.InterfaceTileEntity;
import appeng.tile.storage.ChestTileEntity;
import appeng.util.item.AEItemStack;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import java.io.File;
import java.util.Arrays;
import java.util.concurrent.Future;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldGenSettings;

public final class LiveFixture {
    private static final String WORLD = "ae2ct-1165-fixture";
    private static final boolean REMOTE = Boolean.getBoolean("ae2ct.loopback");
    private static volatile boolean started;
    private static int serverPaused;
    private static long pausedRemaining;
    private static volatile boolean done;
    private static volatile boolean guide;
    private static int ticks;
    private static volatile int bookTicks;
    private static volatile int monitorTicks;
    private static boolean opened;
    private static int confirmAt;
    private static BlockPos base;
    private static Future<ICraftingJob> plan;
    private static ICraftingLink link;
    private static volatile int completed;
    private static int pausedTicks;
    private static volatile int pauseStep;
    private static IActionSource source;
    private static IGrid grid;

    private LiveFixture() {}

    static final class Client {
        private static boolean planOrder;
        private static boolean statusOrder;

        static boolean sort(Minecraft client, boolean plan) {
            if (!com.ctux.backport.time.TimeDisplay.sortable(plan)) return false;
            for (Object element : client.screen.children()) {
                if (!(element instanceof net.minecraft.client.gui.components.Button)) continue;
                net.minecraft.client.gui.components.Button button =
                        (net.minecraft.client.gui.components.Button) element;
                int before = com.ctux.backport.time.TimeDisplay.order(plan);
                if (!button.visible
                        || !button.getMessage()
                                .getString()
                                .equals(
                                        com.ctux.backport.time.TimeDisplay.sortLabel(plan)
                                                .getString())) continue;
                button.onPress();
                if (com.ctux.backport.time.TimeDisplay.order(plan) != (before + 1) % 3)
                    throw new AssertionError("Sort mode did not change");
                System.out.println("FIXTURE sorted " + (plan ? "plan" : "status"));
                return true;
            }
            return false;
        }

        static void tick() {
            Minecraft client = Minecraft.getInstance();
            if (!planOrder
                    && client.screen instanceof appeng.client.gui.me.crafting.CraftConfirmScreen)
                planOrder = sort(client, true);
            if (!statusOrder
                    && client.screen instanceof appeng.client.gui.me.crafting.CraftingCPUScreen)
                statusOrder = sort(client, false);
            if (REMOTE && client.screen instanceof appeng.client.gui.me.crafting.CraftConfirmScreen)
                completed = 1;
            if (completed == 1
                    && client.screen instanceof appeng.client.gui.me.crafting.CraftingCPUScreen
                    && com.ctux.backport.time.TimeDisplay.canSuspend()) {
                boolean paused = com.ctux.backport.time.TimeDisplay.suspended();
                if (pauseStep == 0 && !paused || pauseStep == 1 && paused && ++pausedTicks >= 60) {
                    String label =
                            net.minecraft.client.resources.language.I18n.get(
                                    paused
                                            ? "gui.ae2craftingtime.resume"
                                            : "gui.ae2craftingtime.suspend");
                    for (Object child : client.screen.children()) {
                        if (child instanceof net.minecraft.client.gui.components.Button) {
                            net.minecraft.client.gui.components.Button button =
                                    (net.minecraft.client.gui.components.Button) child;
                            if (button.visible
                                    && button.active
                                    && button.getMessage().getString().equals(label)) {
                                button.onPress();
                                pauseStep++;
                                System.out.println("FIXTURE pressed " + label);
                                break;
                            }
                        }
                    }
                } else if (pauseStep == 2 && !paused) {
                    pauseStep = 3;
                    System.out.println("FIXTURE resumed");
                }
            }
            if (!started && client.screen instanceof TitleScreen && client.getOverlay() == null) {
                started = true;
                if (REMOTE) {
                    client.setScreen(
                            new net.minecraft.client.gui.screens.ConnectScreen(
                                    client.screen, client, "127.0.0.1", 25587));
                    return;
                }
                if (new File(client.gameDirectory, "saves/" + WORLD).exists())
                    throw new IllegalStateException("Expected a new disposable world");
                RegistryAccess.RegistryHolder registries = RegistryAccess.builtin();
                WorldGenSettings defaults = WorldGenSettings.demoSettings(registries);
                net.minecraft.world.level.levelgen.FlatLevelSource flat =
                        new net.minecraft.world.level.levelgen.FlatLevelSource(
                                net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings
                                        .getDefault(
                                                registries.registryOrThrow(
                                                        Registry.BIOME_REGISTRY)));
                client.createLevel(
                        WORLD,
                        new LevelSettings(
                                WORLD,
                                GameType.CREATIVE,
                                false,
                                Difficulty.PEACEFUL,
                                true,
                                new GameRules(),
                                DataPackConfig.DEFAULT),
                        registries,
                        new WorldGenSettings(
                                defaults.seed(),
                                false,
                                false,
                                WorldGenSettings.withOverworld(
                                        registries.registryOrThrow(
                                                Registry.DIMENSION_TYPE_REGISTRY),
                                        defaults.dimensions(),
                                        flat)));
            }
            if (done) {
                if (client.getSingleplayerServer() != null)
                    client.getSingleplayerServer().halt(false);
                if (client.level != null) client.level.disconnect();
                client.clearLevel();
                client.stop();
                return;
            }
            if (client.screen instanceof com.ctux.monitor.MonitorScreen) {
                if (++monitorTicks == 1) System.out.println("FIXTURE monitor open");
                if (monitorTicks == 65) {
                    client.player.closeContainer();
                    if (REMOTE) guide = true;
                }
            }
            if (guide && client.player != null && client.level != null) {
                if (bookTicks == 0 && client.screen == null) {
                    ItemStack book = item("ae2craftingguide:guide");
                    book.getItem().use(client.level, client.player, InteractionHand.MAIN_HAND);
                    if (!(client.screen instanceof BookViewScreen))
                        throw new AssertionError("Guide did not open");
                    if (!planOrder || !statusOrder)
                        throw new AssertionError("Sort controls missing");
                    BookViewScreen screen = (BookViewScreen) client.screen;
                    if (!screen.setPage(1) || !screen.setPage(0))
                        throw new AssertionError("Guide navigation failed");
                    System.out.println("FIXTURE guide open");
                    bookTicks = 1;
                } else if (bookTicks > 0 && ++bookTicks == 80) {
                    client.setScreen(null);
                    guide = false;
                    if (REMOTE) {
                        if (pauseStep != 3)
                            throw new AssertionError("No suspension acknowledgement");
                        System.out.println("FIXTURE PASS client");
                        done = true;
                    }
                }
            }
        }
    }

    static void server(MinecraftServer server) {
        if (REMOTE
                && (server == null
                        || !server.isDedicatedServer()
                        || !"127.0.0.1".equals(server.getLocalIp())
                        || server.getPort() != 25587)) return;
        if (REMOTE && Boolean.getBoolean("ae2ct.verifyRestart")) {
            if (done || !WORLD.equals(server.getWorldData().getLevelName())) return;
            NetworkHistory history = NetworkHistory.of(server.overworld());
            if (history.profiler.snapshotSamples().isEmpty()
                    || history.recipes.snapshotSamples().isEmpty())
                throw new AssertionError("Missing persisted crafting history");
            boolean guideInstalled =
                    Registry.ITEM.containsKey(new ResourceLocation("ae2craftingguide:guide"));
            boolean monitorInstalled =
                    Registry.ITEM.containsKey(new ResourceLocation("ae2issuesmonitor:monitor"));
            if (server.getRecipeManager()
                                    .byKey(new ResourceLocation("ae2craftingguide:guide"))
                                    .isPresent()
                            != guideInstalled
                    || server.getRecipeManager()
                                    .byKey(new ResourceLocation("ae2issuesmonitor:monitor"))
                                    .isPresent()
                            != (guideInstalled && monitorInstalled))
                throw new AssertionError("Incorrect recipe availability");
            System.out.println(
                    "FIXTURE PASS restart guide="
                            + guideInstalled
                            + " monitor="
                            + monitorInstalled);
            done = true;
            return;
        }
        if ((!REMOTE && !started)
                || done
                || server == null
                || !WORLD.equals(server.getWorldData().getLevelName())
                || server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        if (!player.isCreative()) throw new AssertionError("Expected creative mode");
        try {
            run(server.overworld(), player);
        } catch (Exception e) {
            throw new IllegalStateException("Fixture tick " + ticks, e);
        }
    }

    private static ItemStack item(String id) {
        ItemStack result = new ItemStack(Registry.ITEM.get(new ResourceLocation(id)));
        if (result.isEmpty()) throw new AssertionError(id);
        return result;
    }

    private static void block(ServerLevel level, BlockPos pos, String name) {
        if (!level.setBlockAndUpdate(
                pos, Registry.BLOCK.get(new ResourceLocation(name)).defaultBlockState()))
            throw new AssertionError("Cannot place " + name);
    }

    private static void run(ServerLevel level, ServerPlayer player) throws Exception {
        ++ticks;
        if (ticks == 40) {
            com.ctux.backport.core.Settings.server()
                    .features()
                    .setEnabled(
                            com.ctux.ae2craftingtime.core.OptionFeature.CRAFTING_SUSPENSION, true);
            for (String recipe :
                    new String[] {"ae2craftingguide:guide", "ae2issuesmonitor:monitor"}) {
                if (!level.getRecipeManager().byKey(new ResourceLocation(recipe)).isPresent())
                    throw new AssertionError("Missing recipe " + recipe);
            }
            base = player.blockPosition().offset(0, 1, 3);
            block(level, base, "appliedenergistics2:interface");
            block(level, base.above(), "appliedenergistics2:creative_energy_cell");
            block(level, base.east(), "appliedenergistics2:molecular_assembler");
            block(level, base.above().west(), "appliedenergistics2:chest");
            block(level, base.south(), "appliedenergistics2:1k_crafting_storage");
            block(level, base.north(), "ae2issuesmonitor:monitor");
            System.out.println("FIXTURE network placed " + base);
        }
        if (ticks == 65) {
            InterfaceTileEntity provider = (InterfaceTileEntity) level.getBlockEntity(base);
            ChestTileEntity chest = (ChestTileEntity) level.getBlockEntity(base.above().west());
            ItemStack pattern = item("appliedenergistics2:encoded_pattern");
            ItemStack[] in = new ItemStack[9];
            Arrays.fill(in, ItemStack.EMPTY);
            in[0] = new ItemStack(Items.OAK_LOG);
            EncodedPatternItem.encodeCraftingPattern(
                    pattern,
                    in,
                    new ItemStack[] {new ItemStack(Items.OAK_PLANKS, 4)},
                    new ResourceLocation("minecraft:oak_planks"),
                    false);
            FixtureMod.fill(chest, provider, item("appliedenergistics2:1k_storage_cell"), pattern);
            source = new PlayerSource(player, provider);
            grid = provider.getGridNode(AEPartLocation.INTERNAL).getGrid();
            System.out.println("FIXTURE pattern installed");
        }
        if (ticks < 120) return;
        if (ticks > 2000) throw new AssertionError("Timed out waiting for crafting");
        ICraftingGrid crafting = grid.getCache(ICraftingGrid.class);
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        IItemStorageChannel channel =
                Api.instance().storage().getStorageChannel(IItemStorageChannel.class);
        IAEItemStack output = AEItemStack.fromItemStack(new ItemStack(Items.OAK_PLANKS, 64));
        if (ticks == 120) {
            System.out.println("FIXTURE CPUs " + crafting.getCpus().size());
            IAEItemStack logs = AEItemStack.fromItemStack(new ItemStack(Items.OAK_LOG, 32));
            if (storage.getInventory(channel).injectItems(logs, Actionable.MODULATE, source)
                    != null) throw new AssertionError("Logs rejected");
        }
        if (completed == 2) {
            if (REMOTE || !guide && bookTicks >= 80) {
                if (!opened) {
                    opened = true;
                    BlockPos pos = base.north();
                    level.getBlockState(pos)
                            .use(
                                    level,
                                    player,
                                    InteractionHand.MAIN_HAND,
                                    new net.minecraft.world.phys.BlockHitResult(
                                            net.minecraft.world.phys.Vec3.atCenterOf(pos),
                                            net.minecraft.core.Direction.NORTH,
                                            pos,
                                            false));
                } else if (REMOTE
                        ? player.containerMenu == player.inventoryMenu
                        : monitorTicks >= 65) {
                    System.out.println("FIXTURE PASS");
                    done = true;
                }
            }
            return;
        }
        if (link != null && completed == 1) {
            for (appeng.api.networking.crafting.ICraftingCPU cpu : crafting.getCpus()) {
                if (!cpu.isBusy() || !((com.ctux.backport.core.JobView) cpu).ctuxSuspended())
                    continue;
                long remaining =
                        ((appeng.me.cluster.implementations.CraftingCPUCluster) cpu)
                                .getRemainingItemCount();
                if (++serverPaused == 25) pausedRemaining = remaining;
                if (serverPaused > 25 && remaining != pausedRemaining)
                    throw new AssertionError("Dispatched while suspended");
            }
        }
        if (plan == null) {
            plan = crafting.beginCraftingJob(level, grid, source, output, null);
        } else if (link == null && plan.isDone()) {
            ICraftingJob job = plan.get();
            if (job.isSimulation()) throw new AssertionError("Simulation only");
            if (completed == 1) {
                if (confirmAt == 0) {
                    if (!appeng.container.ContainerOpener.openContainer(
                            appeng.container.me.crafting.CraftConfirmContainer.TYPE,
                            player,
                            appeng.container.ContainerLocator.forTileEntity(
                                    level.getBlockEntity(base.above().west()))))
                        throw new AssertionError("Plan did not open");
                    appeng.container.me.crafting.CraftConfirmContainer confirm =
                            (appeng.container.me.crafting.CraftConfirmContainer)
                                    player.containerMenu;
                    confirm.setItemToCreate(output);
                    confirm.setJob(plan);
                    confirmAt = ticks;
                    System.out.println("FIXTURE plan open");
                    return;
                }
                if (ticks - confirmAt < 100) return;
                com.ctux.backport.time.Timing timing =
                        com.ctux.backport.time.Timing.capture(player);
                if (timing == null
                        || timing.seconds <= 0
                        || !timing.rates.containsKey(Items.OAK_PLANKS))
                    throw new AssertionError("Missing plan total or recipe");
                player.closeContainer();
            }
            link = crafting.submitJob(job, null, null, false, source);
            if (link == null) throw new AssertionError("No CPU accepted job");
            if (!appeng.container.ContainerOpener.openContainer(
                    appeng.container.me.crafting.CraftingCPUContainer.TYPE,
                    player,
                    appeng.container.ContainerLocator.forTileEntity(
                            level.getBlockEntity(base.south()))))
                throw new AssertionError("Status did not open");
            System.out.println("FIXTURE job submitted");
        } else if (link != null && crafting.getCpus().stream().noneMatch(c -> c.isBusy())) {
            NetworkHistory data = NetworkHistory.of(grid);
            player.closeContainer();
            long estimate = data.profiler.remainingSeconds(NetworkHistory.key(grid, output), 64, 0);
            if (estimate < 0) throw new AssertionError("No learned estimate");
            System.out.println(
                    "FIXTURE completed "
                            + (++completed)
                            + " estimate="
                            + estimate
                            + " recipes="
                            + data.recipes.snapshotSamples().size());
            link = null;
            plan = null;
            if (completed == 2) {
                if (REMOTE ? serverPaused < 20 : pauseStep != 3)
                    throw new AssertionError("Suspension round trip missing");
                IAEItemStack stored =
                        storage.getInventory(channel).getStorageList().findPrecise(output);
                if (stored == null || stored.getStackSize() != 128)
                    throw new AssertionError("Expected 128 planks");
                guide = true;
            }
        }
    }
}
