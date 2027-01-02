package com.ctux.backport.core;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerAboutToStartEvent;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod("ae2craftingcore")
public final class CoreMod {
    private static final net.minecraftforge.fml.network.simple.SimpleChannel channel =
            net.minecraftforge.fml.network.NetworkRegistry.newSimpleChannel(
                    new net.minecraft.resources.ResourceLocation("ae2craftingcore", "settings"),
                    () -> "1",
                    "1"::equals,
                    "1"::equals);

    static void send(SettingsPacket packet) {
        channel.sendToServer(packet);
    }

    private static final class Reply {
        final SettingsPacket packet;

        Reply(SettingsPacket packet) {
            this.packet = packet;
        }
    }

    private static final class Client {
        static void register() {
            net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get()
                    .getModEventBus()
                    .addListener(
                            (net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) ->
                                    event.enqueueWork(
                                            () ->
                                                    net.minecraftforge.fml.client.registry
                                                            .ClientRegistry.registerKeyBinding(
                                                            SettingsScreen.KEY)));
            MinecraftForge.EVENT_BUS.addListener(
                    (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                            SettingsScreen.poll();
                    });
        }
    }

    public CoreMod() {
        channel.registerMessage(
                0,
                SettingsPacket.class,
                SettingsPacket::encode,
                SettingsPacket::new,
                (packet, context) -> {
                    var player = context.get().getSender();
                    context.get()
                            .enqueueWork(
                                    () -> {
                                        SettingsPacket response = packet.handle(player);
                                        if (response != null)
                                            channel.send(
                                                    net.minecraftforge.fml.network.PacketDistributor
                                                            .PLAYER
                                                            .with(() -> player),
                                                    new Reply(response));
                                    });
                    context.get().setPacketHandled(true);
                },
                java.util.Optional.of(
                        net.minecraftforge.fml.network.NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(
                1,
                Reply.class,
                (reply, buf) -> reply.packet.encode(buf),
                buf -> new Reply(new SettingsPacket(buf)),
                (reply, context) -> {
                    context.get().enqueueWork(() -> SettingsScreen.accept(reply.packet));
                    context.get().setPacketHandled(true);
                },
                java.util.Optional.of(
                        net.minecraftforge.fml.network.NetworkDirection.PLAY_TO_CLIENT));
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) Client.register();
        Settings.initialize(FMLPaths.CONFIGDIR.get(), ModList.get().isLoaded("ae2craftingtime"));
        MinecraftForge.EVENT_BUS.addListener(
                (FMLServerAboutToStartEvent event) -> Settings.start(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.fml.event.server.FMLServerStoppingEvent event) ->
                        Settings.stop(event.getServer()));
    }
}
