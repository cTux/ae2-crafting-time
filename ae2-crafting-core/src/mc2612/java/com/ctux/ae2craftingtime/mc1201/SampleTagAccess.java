package com.ctux.ae2craftingtime.mc1201;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

final class SampleTagAccess {
    private SampleTagAccess() {}

    static String text(CompoundTag tag, String key) { return tag.getStringOr(key, ""); }
    static long number(CompoundTag tag, String key) { return tag.getLongOr(key, 0); }
    static ListTag samples(CompoundTag tag) { return tag.getListOrEmpty("samples"); }
}
