package com.ctux.ae2craftingtime.mc1201;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

final class SampleTagAccess {
    private SampleTagAccess() {}

    static String text(CompoundTag tag, String key) {
        return tag.getString(key);
    }

    static long number(CompoundTag tag, String key) {
        return tag.getLong(key);
    }

    static ListTag samples(CompoundTag tag) {
        return tag.getList("samples", 10);
    }
}
