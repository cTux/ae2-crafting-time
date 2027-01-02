package com.ctux.backport.time;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

final class DelayNotice {
    static final int PLATE = 0, CLEAR = 1, BEAM = 2, BORDER = 3;
    final UUID id;
    final ResourceLocation item;
    final String dimension;
    final List<Long> positions;
    final boolean chat;
    final int mode;

    DelayNotice(
            UUID id, String name, String dimension, List<Long> positions, boolean chat, int mode) {
        this.id = id;
        this.item = new ResourceLocation(name);
        this.dimension = dimension;
        this.positions = List.copyOf(positions);
        this.chat = chat;
        this.mode = mode;
    }

    DelayNotice(FriendlyByteBuf buf) {
        id = buf.readUUID();
        item = buf.readResourceLocation();
        dimension = buf.readUtf(256);
        chat = buf.readBoolean();
        mode = buf.readUnsignedByte();
        int count = buf.readUnsignedByte();
        if (count > 16 || mode > BORDER)
            throw new IllegalArgumentException("Invalid provider highlight");
        positions = new ArrayList<>(count);
        for (int i = 0; i < count; i++) positions.add(buf.readLong());
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeResourceLocation(item);
        buf.writeUtf(dimension, 256);
        buf.writeBoolean(chat);
        buf.writeByte(mode);
        buf.writeByte(positions.size());
        positions.forEach(buf::writeLong);
    }
}
