package com.ctux.split.guide.driver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class GuideDriverStack {
    static ItemStack read(Path file, ServerPlayer player) throws IOException {
        try (var input = Files.newInputStream(file)) {
            return ItemStack.of(NbtIo.readCompressed(input));
        }
    }
    static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
    static String serialize(ItemStack stack, ServerPlayer player) {
        return stack.save(new CompoundTag()).toString();
    }
    static boolean matchesSource(Path file, ItemStack stack, ServerPlayer player) throws IOException {
        try (var input = Files.newInputStream(file)) {
            return NbtIo.readCompressed(input).equals(stack.save(new CompoundTag()));
        }
    }
}
