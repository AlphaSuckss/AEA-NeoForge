package dev.alphasucks.aea.gui.mixin;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import dev.alphasucks.aea.gui.GuiExtras;
import dev.overgrown.apoli.gui.GuiElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** GuiElement.CODEC: reads aea:model, and the extra button actions. */
@Mixin(targets = "dev.overgrown.apoli.gui.GuiElement$1", remap = false)
public abstract class GuiElementCodecMixin {
    @Inject(method = "decode", at = @At("HEAD"), cancellable = true)
    private <T> void aea$model(DynamicOps<T> ops, T input, CallbackInfoReturnable<DataResult<Pair<GuiElement, T>>> cir) {
        DataResult<Pair<GuiElement, T>> model = GuiExtras.readModel(ops, input);
        if (model != null) cir.setReturnValue(model);
    }

    @Inject(method = "decode", at = @At("RETURN"), cancellable = true)
    private <T> void aea$buttonActions(DynamicOps<T> ops, T input, CallbackInfoReturnable<DataResult<Pair<GuiElement, T>>> cir) {
        cir.setReturnValue(GuiExtras.readButtonActions(ops, input, cir.getReturnValue()));
    }
}
