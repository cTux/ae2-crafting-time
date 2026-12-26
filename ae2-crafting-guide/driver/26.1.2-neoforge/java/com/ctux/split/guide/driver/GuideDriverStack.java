package com.ctux.split.guide.driver;

import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class GuideDriverStack {
    static ItemStack read(Path file, ServerPlayer player) throws IOException {
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return ItemStack.CODEC.parse(ops,
                NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap())).getOrThrow();
    }
    static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
    static String serialize(ItemStack stack, ServerPlayer player) {
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return ItemStack.CODEC.encodeStart(ops, stack).getOrThrow().toString();
    }
    static boolean matchesSource(Path file, ItemStack stack, ServerPlayer player) throws IOException {
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap())
                .equals(ItemStack.CODEC.encodeStart(ops, stack).getOrThrow());
    }
}
