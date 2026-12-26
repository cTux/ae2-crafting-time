package com.ctux.split.guide.mixin;

import appeng.client.guidebook.compiler.PageCompiler;
import appeng.client.guidebook.compiler.ParsedGuidePage;
import com.ctux.split.guide.content.GuidePageSelection;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Filter before AE2 builds its navigation and search indices. */
@Mixin(targets = "appeng.client.guidebook.Guide$ReloadListener", remap = false)
public abstract class Ae2GuidePagesMixin {
    @ModifyVariable(method = "apply", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private Map<ResourceLocation, ParsedGuidePage> selectChapters(
            Map<ResourceLocation, ParsedGuidePage> pages) {
        if (pages.keySet().stream().noneMatch(id -> id.toString().equals("ae2craftingtime:index.md")))
            return pages;
        return GuidePageSelection.select(pages,
                com.ctux.ae2craftingtime.core.SplitCapabilities.has("ae2craftingtime"),
                "uk_ua".equals(net.minecraft.client.Minecraft.getInstance().getLanguageManager().getSelected()),
                (id, source) -> PageCompiler.parse("ae2craftingguide", id, source));
    }
}
