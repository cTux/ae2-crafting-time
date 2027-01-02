package com.ctux.backport.time;

import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.CraftingSuspension.Request;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;

@Mod("ae2craftingtime")
public final class TimeMod {
    static void send(Request request) {
        channel.sendToServer(request);
    }

    private static final net.minecraftforge.fml.network.simple.SimpleChannel channel =
            NetworkRegistry.newSimpleChannel(
                    new ResourceLocation("ae2craftingtime", "timing"),
                    () -> "1",
                    "1"::equals,
                    "1"::equals);

    public TimeMod() {
        channel.registerMessage(
                1,
                Request.class,
                (request, buf) -> buf.writeBytes(CraftingSuspension.encode(request)),
                Timing::request,
                (request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (request != null) ctx.get().enqueueWork(() -> Timing.apply(player, request));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(
                0,
                Timing.class,
                Timing::encode,
                Timing::decode,
                (value, ctx) -> {
                    ctx.get().enqueueWork(() -> TimeDisplay.accept(value));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        MinecraftForge.EVENT_BUS.addListener(
                (TickEvent.PlayerTickEvent event) -> {
                    if (event.phase != TickEvent.Phase.END
                            || !(event.player instanceof ServerPlayer player)
                            || player.tickCount % 10 != 0) return;
                    Timing update = Timing.capture(player);
                    if (update != null)
                        channel.send(PacketDistributor.PLAYER.with(() -> player), update);
                });
    }
}
