package com.ctux.ae2craftingtime.mc1201.mixin;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.ctux.ae2craftingtime.mc1201.CoreMenuAccess;
import com.ctux.ae2craftingtime.mc1201.CraftingSuspensionResolver;
import com.ctux.ae2craftingtime.mc1201.NativePlayerPause;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CraftingCPUMenu.class)
public abstract class ReplacementCpuMenuMixin implements CoreMenuAccess.Replacements {
    @Override
    public ICraftingCPU ae2craftingtime$replacement(IGrid grid) {
        return CraftingSuspensionResolver.replacement((CraftingCPUMenu) (Object) this, grid);
    }

    @Override
    public Object ae2craftingtime$profileScope(ICraftingCPU cpu) {
        var logic = CraftingSuspensionResolver.logic(cpu);
        return logic instanceof NativePlayerPause ? logic : cpu;
    }
}
