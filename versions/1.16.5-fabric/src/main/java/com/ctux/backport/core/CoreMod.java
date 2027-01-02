package com.ctux.backport.core;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class CoreMod implements ModInitializer {
    private static final net.minecraft.resources.ResourceLocation SETTINGS =
            new net.minecraft.resources.ResourceLocation("ae2craftingcore", "settings");

    static void send(SettingsPacket packet) {
        var buf = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        packet.encode(buf);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(SETTINGS, buf);
    }

    private static final class Client {
        static void register() {
            net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                    SettingsScreen.KEY);
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                    .register(client -> SettingsScreen.poll());
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                    .registerGlobalReceiver(
                            SETTINGS,
                            (client, handler, buf, sender) -> {
                                var packet = new SettingsPacket(buf);
                                client.execute(() -> SettingsScreen.accept(packet));
                            });
        }
    }

    @Override
    public void onInitialize() {
        var loader = FabricLoader.getInstance();
        Settings.initialize(loader.getConfigDir(), loader.isModLoaded("ae2craftingtime"));
        ServerLifecycleEvents.SERVER_STARTING.register(Settings::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(Settings::stop);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                SETTINGS,
                (server, player, handler, buf, sender) -> {
                    var packet = new SettingsPacket(buf);
                    server.execute(
                            () -> {
                                var response = packet.handle(player);
                                if (response == null) return;
                                var reply =
                                        net.fabricmc.fabric.api.networking.v1.PacketByteBufs
                                                .create();
                                response.encode(reply);
                                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
                                        player, SETTINGS, reply);
                            });
                });
        if (loader.getEnvironmentType() == net.fabricmc.api.EnvType.CLIENT) Client.register();
    }
}
