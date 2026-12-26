package com.ctux.split.guide.driver;

import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class GuideDriverStack {
    static ItemStack read(Path file, ServerPlayer player) throws IOException {
        return ItemStack.parseOptional(player.registryAccess(),
                NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
    }
    static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
    static String serialize(ItemStack stack, ServerPlayer player) {
        return stack.save(player.registryAccess()).toString();
    }
    static boolean matchesSource(Path file, ItemStack stack, ServerPlayer player) throws IOException {
        return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap())
                .equals(stack.save(player.registryAccess()));
    }
}
