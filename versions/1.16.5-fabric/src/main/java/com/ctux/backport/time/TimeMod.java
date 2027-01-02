package com.ctux.backport.time;

import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.CraftingSuspension.Request;
import com.ctux.split.core.internal.Incidents;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;

public final class TimeMod implements ModInitializer {
    private static final ResourceLocation SYNC = new ResourceLocation("ae2craftingtime", "timing");

    private static final ResourceLocation PAUSE =
            new ResourceLocation("ae2craftingtime", "suspend");

    private static final ResourceLocation ROW = new ResourceLocation("ae2craftingtime", "row");

    static void send(RowAction action) {
        var buf = PacketByteBufs.create();
        action.encode(buf);
        ClientPlayNetworking.send(ROW, buf);
    }

    static void send(Request request) {
        var buf = PacketByteBufs.create();
        buf.writeBytes(CraftingSuspension.encode(request));
        ClientPlayNetworking.send(PAUSE, buf);
    }

    @Override
    public void onInitialize() {
        ServerPlayNetworking.registerGlobalReceiver(
                ROW,
                (server, player, handler, buf, sender) -> {
                    RowAction action = new RowAction(buf);
                    server.execute(() -> action.apply(player));
                });
        Incidents.notifyDelay =
                (player, id) -> {
                    if (!ServerPlayNetworking.canSend(player, DELAY)) return;
                    var buf = PacketByteBufs.create();
                    new DelayNotice(id).encode(buf);
                    ServerPlayNetworking.send(player, DELAY, buf);
                };
        ServerPlayNetworking.registerGlobalReceiver(
                PAUSE,
                (server, player, handler, buf, sender) -> {
                    Request request = Timing.request(buf);
                    if (request != null) server.execute(() -> Timing.apply(player, request));
                });
        ServerTickEvents.END_SERVER_TICK.register(
                server -> {
                    if (server.getTickCount() % 10 != 0) return;
                    for (var player : server.getPlayerList().getPlayers()) {
                        if (!ServerPlayNetworking.canSend(player, SYNC)) continue;
                        Timing update = Timing.capture(player);
                        if (update != null) {
                            var buf = PacketByteBufs.create();
                            update.encode(buf);
                            ServerPlayNetworking.send(player, SYNC, buf);
                        }
                    }
                });
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) Client.register();
    }

    private static final ResourceLocation DELAY = new ResourceLocation("ae2craftingtime", "delay");

    private static final class Client {
        static void register() {
            ClientPlayNetworking.registerGlobalReceiver(
                    DELAY,
                    (client, handler, buf, sender) -> {
                        DelayNotice notice = new DelayNotice(buf);
                        client.execute(() -> TimeDisplay.delayed(notice));
                    });
            ClientPlayNetworking.registerGlobalReceiver(
                    SYNC,
                    (client, handler, buf, sender) -> {
                        Timing update = Timing.decode(buf);
                        client.execute(() -> TimeDisplay.accept(update));
                    });
        }
    }
}
