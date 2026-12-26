package com.ctux.split.guide.mixin;

import com.ctux.split.guide.content.GuidePageSelection;
import guideme.compiler.PageCompiler;
import guideme.compiler.ParsedGuidePage;
import guideme.internal.MutableGuide;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "guideme.internal.GuideReloadListener", remap = false)
public abstract class GuidePagesMixin {
    @Redirect(method = "apply", at = @At(value = "INVOKE",
            target = "Lguideme/internal/MutableGuide;setPages(Ljava/util/Map;)V"), require = 1)
    private void selectChapters(MutableGuide guide, Map<ResourceLocation, ParsedGuidePage> pages) {
        if (!guide.getId().toString().equals("ae2craftingtime:guide")) {
            guide.setPages(pages);
            return;
        }
        guide.setPages(GuidePageSelection.select(pages,
                com.ctux.ae2craftingtime.core.SplitCapabilities.has("ae2craftingtime"),
                "uk_ua".equals(guideme.internal.util.LangUtil.getCurrentLanguage()),
                (id, source) -> PageCompiler.parse("ae2craftingguide",
                        guideme.internal.util.LangUtil.getCurrentLanguage(), id, source)));
    }
}
