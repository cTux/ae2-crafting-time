package com.ctux.ae2craftingtime.testdriver;

import com.mojang.brigadier.CommandDispatcher;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;

final class FabricCommands {
    static final String WORLD = "ttc-fabric1192";

    static void register(Consumer<CommandDispatcher<CommandSourceStack>> register) {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registries, environment) -> register.accept(dispatcher));
    }
}
