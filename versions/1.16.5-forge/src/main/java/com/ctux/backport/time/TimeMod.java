package com.ctux.backport.time;

import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.core.CraftingSuspension.Request;
import com.ctux.split.core.internal.Incidents;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

@Mod("ae2craftingtime")
public final class TimeMod {
    static void send(RowAction action) {
        channel.sendToServer(action);
    }

    static void send(Request request) {
        channel.sendToServer(request);
    }

    private static final SimpleChannel channel =
            NetworkRegistry.newSimpleChannel(
                    new ResourceLocation("ae2craftingtime", "timing"),
                    () -> "1",
                    "1"::equals,
                    "1"::equals);

    static void send(ServerPlayer player, DelayNotice notice) {
        channel.send(PacketDistributor.PLAYER.with(() -> player), notice);
    }

    private static final class Client {
        static void register() {
            MinecraftForge.EVENT_BUS.addListener(
                    (net.minecraftforge.client.event.RenderWorldLastEvent e) ->
                            ProviderMarkers.render(e.getMatrixStack()));
        }
    }

    static void send(CpuCycle cycle) {
        channel.sendToServer(cycle);
    }

    public TimeMod() {
        channel.registerMessage(
                4,
                CpuCycle.class,
                CpuCycle::encode,
                CpuCycle::new,
                (cycle, ctx) -> {
                    var player = ctx.get().getSender();
                    ctx.get().enqueueWork(() -> cycle.apply(player));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(
                3,
                RowAction.class,
                RowAction::encode,
                RowAction::new,
                (action, context) -> {
                    var player = context.get().getSender();
                    context.get().enqueueWork(() -> action.apply(player));
                    context.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        Incidents.notifyDelay = ProviderLocate::warn;
        Incidents.clearDelay =
                (p, id) ->
                        send(
                                p,
                                new DelayNotice(
                                        id,
                                        "minecraft:air",
                                        "",
                                        java.util.List.of(),
                                        false,
                                        DelayNotice.CLEAR));
        MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.RegisterCommandsEvent e) ->
                        ProviderLocate.register(e.getDispatcher()));
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) Client.register();
        channel.registerMessage(
                2,
                DelayNotice.class,
                DelayNotice::encode,
                DelayNotice::new,
                (notice, ctx) -> {
                    ctx.get().enqueueWork(() -> TimeDisplay.delayed(notice));
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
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
