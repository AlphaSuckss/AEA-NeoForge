package dev.alphasucks.aea.gui.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alphasucks.aea.gui.GuiExtras;
import dev.alphasucks.aea.gui.ModelElement;
import dev.alphasucks.aea.gui.client.ModelElementRenderer;
import dev.overgrown.apoli.client.gui.GuiScreen;
import dev.overgrown.apoli.gui.GuiElement;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;
import java.util.Map;

/** Draws aea:model elements in their place among the other elements. */
@Mixin(value = GuiScreen.class, remap = false)
public abstract class GuiScreenMixin {
    @Unique private final Map<GuiElement, ModelElementRenderer.State> aea$models = new IdentityHashMap<>();

    @ModifyExpressionValue(method = "renderBg", at = @At(value = "INVOKE",
        target = "Ldev/overgrown/apoli/gui/GuiLayout;element(I)Ldev/overgrown/apoli/gui/GuiElement;"))
    private GuiElement aea$drawModel(GuiElement element, @Local(argsOnly = true) GuiGraphics graphics,
                                     @Local(argsOnly = true) float partialTick,
                                     @Local(argsOnly = true, ordinal = 0) int mouseX,
                                     @Local(argsOnly = true, ordinal = 1) int mouseY) {
        ModelElement model = GuiExtras.model(element);
        if (model != null) {
            GuiScreen screen = (GuiScreen) (Object) this;
            ModelElementRenderer.draw(screen, graphics, screen.getMenu().box(model.placement()), model,
                aea$models.computeIfAbsent(element, key -> new ModelElementRenderer.State()), mouseX, mouseY, partialTick);
        }
        return element;
    }
}
