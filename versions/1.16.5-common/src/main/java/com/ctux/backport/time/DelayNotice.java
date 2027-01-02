package com.ctux.backport.time;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

final class DelayNotice {
    final ResourceLocation item;

    DelayNotice(String name) {
        item = new ResourceLocation(name);
    }

    DelayNotice(FriendlyByteBuf buf) {
        item = buf.readResourceLocation();
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeResourceLocation(item);
    }
}
