package com.ctux.ae2craftingtime.mc1201.legacy.time.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerTop {
    @Accessor("leftPos")
    int craftingLeft();

    @Accessor("imageWidth")
    int craftingWidth();

    @Accessor("topPos")
    int craftingTop();
}
