package com.ctux.ae2craftingtime.testdriver;

final class DriverPlatform {
    static byte[] encodeResourceKey(
            appeng.api.stacks.AEKey key, net.minecraft.client.Minecraft minecraft) {
        var buffer =
                new net.minecraft.network.RegistryFriendlyByteBuf(
                        io.netty.buffer.Unpooled.buffer(),
                        minecraft.level.registryAccess(),
                        net.neoforged.neoforge.network.connection.ConnectionType.OTHER);
        try {
            appeng.api.stacks.AEKey.writeKey(buffer, key);
            var bytes = new byte[buffer.readableBytes()];
            buffer.getBytes(buffer.readerIndex(), bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    static void captureSuite(
            net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate template,
            net.minecraft.server.level.ServerLevel level,
            net.minecraft.core.BlockPos min,
            net.minecraft.core.Vec3i size) {
        template.fillFromWorld(level, min, size, false, net.minecraft.world.level.block.Blocks.AIR);
    }

    static com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData suiteSavedData(
            net.minecraft.server.level.ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(
                        com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData.FACTORY,
                        com.ctux.ae2craftingtime.mc1201.Ae2CraftingTimeSavedData.FILE_ID);
    }

    static void openChat(net.minecraft.client.Minecraft minecraft) {
        minecraft.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
    }

    static boolean modifiers(net.minecraft.client.Minecraft minecraft, boolean reset) {
        return net.minecraft.client.gui.screens.Screen.hasControlDown()
                && net.minecraft.client.gui.screens.Screen.hasAltDown() == reset;
    }

    static boolean focus(net.minecraft.client.Minecraft minecraft) {
        return StandardAe2Scenario.focus(minecraft.getWindow().getWindow());
    }

    static double blockInteractionRange(net.minecraft.client.Minecraft minecraft) {
        return minecraft.player.blockInteractionRange();
    }

    static void cloneEntry(
            appeng.client.gui.me.common.MEStorageScreen<?> screen,
            appeng.menu.me.common.GridInventoryEntry entry) {
        ((com.ctux.ae2craftingtime.testdriver.mixin.MEStorageScreenAccessor) screen)
                .ae2craftingtime_test_driver$click(
                        entry, 2, net.minecraft.world.inventory.ClickType.CLONE);
    }

    static boolean scroll(
            net.minecraft.client.gui.screens.Screen screen, double x, double y, double delta) {
        return screen.mouseScrolled(x, y, 0, delta);
    }

    static void click(net.minecraft.client.Minecraft minecraft, double x, double y) {
        minecraft.screen.mouseClicked(x, y, 0);
    }

    static void doubleClick(net.minecraft.client.Minecraft minecraft, double x, double y) {
        click(minecraft, x, y);
        click(minecraft, x, y);
    }

    static void clickAndRelease(net.minecraft.client.Minecraft minecraft, double x, double y) {
        click(minecraft, x, y);
        minecraft.screen.mouseReleased(x, y, 0);
    }

    static final String IMPORT_EXPORT_ID = "ae2importexportcard";
    static final String EXTENDED_AE_ID = "extendedae";
    static final String TARGET = "1.21.1-neoforge";

    static AddonCpuFixture<?> baseFixture(String scenario) {
        return new NeoForgeBaseFixture();
    }

    static net.minecraft.world.item.ItemStack processingPattern(
            appeng.api.stacks.GenericStack input, appeng.api.stacks.GenericStack output) {
        return ServerDriverPlatform.processingPattern(input, output);
    }

    static boolean isModLoaded(String id) {
        return net.neoforged.fml.ModList.get().isLoaded(id);
    }

    static WirelessTerminalFixture wcwtTerminal() {
        return new WcwtTerminalFixture();
    }

    static void clearLevel(net.minecraft.client.Minecraft minecraft) {
        minecraft.disconnect(new net.minecraft.client.gui.screens.TitleScreen());
    }

    static void disconnectLevel(net.minecraft.client.Minecraft minecraft) {
        var connection = minecraft.getConnection().getConnection();
        var before = connection.isConnected();
        minecraft.level.disconnect();
        var afterTransport = connection.isConnected();
        clearLevel(minecraft);
        System.out.println(
                "AE2CT normal disconnect target="
                        + TARGET
                        + " before="
                        + before
                        + " afterTransport="
                        + afterTransport
                        + " afterClear="
                        + connection.isConnected());
    }

    static void resizeScreen(
            net.minecraft.client.Minecraft minecraft,
            net.minecraft.client.gui.screens.Screen screen,
            int width,
            int height) {
        screen.resize(minecraft, width, height);
    }

    static void resizeDisplay(net.minecraft.client.Minecraft minecraft) {
        minecraft.resizeDisplay();
    }

    static void openWorld(net.minecraft.client.Minecraft minecraft, String world) {
        minecraft
                .createWorldOpenFlows()
                .openWorld(
                        world,
                        () ->
                                minecraft.setScreen(
                                        new net.minecraft.client.gui.screens.TitleScreen()));
    }

    static void connectServer(
            net.minecraft.client.Minecraft minecraft,
            net.minecraft.client.multiplayer.ServerData server) {
        connectServer(minecraft, new net.minecraft.client.gui.screens.TitleScreen(), server);
    }

    static net.minecraft.client.gui.screens.Screen prepareInitialDedicatedConnect(
            net.minecraft.client.Minecraft minecraft) {
        var multiplayer =
                new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(
                        new net.minecraft.client.gui.screens.TitleScreen());
        minecraft.setScreen(multiplayer);
        return multiplayer;
    }

    static void connectInitialDedicatedServer(
            net.minecraft.client.gui.screens.Screen parent,
            net.minecraft.client.multiplayer.ServerData server) {
        var multiplayer =
                (net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen) parent;
        var accessor =
                (com.ctux.ae2craftingtime.testdriver.mixin.JoinMultiplayerScreenAccessor)
                        multiplayer;
        accessor.ae2craftingtime_test_driver$setEditingServer(server);
        accessor.ae2craftingtime_test_driver$directJoinCallback(true);
    }

    static void connectServer(
            net.minecraft.client.Minecraft minecraft,
            net.minecraft.client.gui.screens.Screen parent,
            net.minecraft.client.multiplayer.ServerData server) {
        net.minecraft.client.gui.screens.ConnectScreen.startConnecting(
                parent,
                minecraft,
                net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(server.ip),
                server,
                false,
                null);
    }

    static net.minecraft.client.multiplayer.ServerData server(String address) {
        return new net.minecraft.client.multiplayer.ServerData(
                "AE2CT dedicated smoke",
                address,
                net.minecraft.client.multiplayer.ServerData.Type.OTHER);
    }

    static void configureRequester(
            com.almostreliable.merequester.requester.RequesterBlockEntity requester,
            appeng.api.stacks.GenericStack stack) {
        requester.getRequestManager().setStack(0, stack);
        requester.getRequestManager().get(0).updateState(false);
    }
}
