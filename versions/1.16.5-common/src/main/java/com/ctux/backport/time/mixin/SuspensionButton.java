package com.ctux.backport.time.mixin;

import appeng.client.gui.me.crafting.CraftingCPUScreen;
import com.ctux.backport.time.TimeDisplay;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingCPUScreen.class, remap = false)
public abstract class SuspensionButton extends Screen {
    @Shadow @Final private Button cancel;
    @Unique private Button ctuxButton;

    protected SuspensionButton(Component title) {
        super(title);
    }

    @Inject(method = "updateBeforeRender", at = @At("TAIL"), require = 0)
    private void ctuxUpdate(CallbackInfo ci) {
        if (ctuxButton == null || !buttons.contains(ctuxButton)) {
            ctuxButton =
                    addButton(
                            new Button(
                                    0,
                                    0,
                                    54,
                                    20,
                                    new TranslatableComponent("gui.ae2craftingtime.suspend"),
                                    b -> TimeDisplay.toggle()));
        }
        ctuxButton.x = cancel.x - 57;
        ctuxButton.y = cancel.y;
        ctuxButton.visible = cancel.visible && cancel.active && TimeDisplay.canSuspend();
        ctuxButton.setMessage(
                new TranslatableComponent(
                        TimeDisplay.suspended()
                                ? "gui.ae2craftingtime.resume"
                                : "gui.ae2craftingtime.suspend"));
    }
}
