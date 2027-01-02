package com.ctux.backport.time;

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
    public TimeMod() {
        var channel =
                NetworkRegistry.newSimpleChannel(
                        new ResourceLocation("ae2craftingtime", "timing"),
                        () -> "1",
                        "1"::equals,
                        "1"::equals);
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
