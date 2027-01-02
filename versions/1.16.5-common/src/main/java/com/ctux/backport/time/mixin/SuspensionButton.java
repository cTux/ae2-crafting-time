package com.ctux.backport.time.mixin;

import appeng.client.gui.me.crafting.CraftingCPUScreen;
import appeng.container.me.crafting.CraftingStatus;
import appeng.container.me.crafting.CraftingStatusEntry;
import com.ctux.backport.time.TimeDisplay;
import java.util.List;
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
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingCPUScreen.class, remap = false)
public abstract class SuspensionButton extends Screen {
    @Shadow @Final private Button cancel;

    @Unique
    private int ctuxY() {
        return (Object) this instanceof appeng.client.gui.me.crafting.CraftingStatusScreen
                ? cancel.y + 26
                : cancel.y;
    }

    @Unique private Button ctuxButton;
    @Unique private Button ctuxOrder;

    @Redirect(
            method = "drawFG",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lappeng/container/me/crafting/CraftingStatus;getEntries()Ljava/util/List;"),
            require = 0)
    private List<CraftingStatusEntry> ctuxEntries(CraftingStatus table) {
        return TimeDisplay.sorted(
                table.getEntries(),
                false,
                e -> e.getItem(),
                e -> e.getActiveAmount() + e.getPendingAmount());
    }

    @Inject(method = "updateBeforeRender", at = @At("TAIL"), require = 0)
    private void ctuxSort(CallbackInfo ci) {
        if (ctuxOrder == null || !buttons.contains(ctuxOrder))
            ctuxOrder =
                    addButton(
                            new Button(
                                    0,
                                    0,
                                    50,
                                    20,
                                    TimeDisplay.sortLabel(false),
                                    b -> TimeDisplay.cycle(false)));
        ctuxOrder.x = ctuxY() == cancel.y ? cancel.x - 111 : cancel.x - 68;
        ctuxOrder.y = ctuxY();
        ctuxOrder.visible = cancel.visible && TimeDisplay.sortable(false);
        ctuxOrder.setMessage(TimeDisplay.sortLabel(false));
    }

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
        ctuxButton.x = ctuxY() == cancel.y ? cancel.x - 57 : cancel.x - 4;
        ctuxButton.y = ctuxY();
        ctuxButton.visible = cancel.visible && cancel.active && TimeDisplay.canSuspend();
        ctuxButton.setMessage(
                new TranslatableComponent(
                        TimeDisplay.suspended()
                                ? "gui.ae2craftingtime.resume"
                                : "gui.ae2craftingtime.suspend"));
    }
}
