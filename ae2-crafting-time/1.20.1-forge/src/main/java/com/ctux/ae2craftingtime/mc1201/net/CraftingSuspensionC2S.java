package com.ctux.ae2craftingtime.mc1201.net;

import com.ctux.ae2craftingtime.core.CraftingSuspension;
import com.ctux.ae2craftingtime.mc1201.CoreSuspensionOperation;
import com.ctux.ae2craftingtime.mc1201.StatsNetwork;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

public record CraftingSuspensionC2S(CraftingSuspension.Request request) {
    public static void encode(CraftingSuspensionC2S packet, FriendlyByteBuf buffer) {
        buffer.writeBytes(CraftingSuspension.encode(packet.request));
    }

    public static CraftingSuspensionC2S decode(FriendlyByteBuf buffer) {
        if (buffer.readableBytes() != CraftingSuspension.LENGTH)
            throw new IllegalArgumentException("Invalid suspension request length");
        var bytes = new byte[CraftingSuspension.LENGTH];
        buffer.readBytes(bytes);
        return new CraftingSuspensionC2S(CraftingSuspension.decodeRequest(bytes));
    }

    public static void handle(
            CraftingSuspensionC2S packet, Supplier<NetworkEvent.Context> supplier) {
        var context = supplier.get();
        context.enqueueWork(
                () -> {
                    var player = context.getSender();
                    if (player != null && StatsNetwork.canSend(player))
                        CoreSuspensionOperation.request(player, packet.request);
                });
        context.setPacketHandled(true);
    }
}
