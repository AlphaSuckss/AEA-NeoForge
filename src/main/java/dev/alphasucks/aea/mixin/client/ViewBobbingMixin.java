package dev.alphasucks.aea.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only for the world: the hand is drawn at its normal size, so it keeps its normal bobbing. */
@Mixin(GameRenderer.class)
public abstract class ViewBobbingMixin {
    private static final String BOB = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V";

    @Shadow @Final Minecraft minecraft;
    @Unique private boolean aea$bobbingWorld;

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = BOB))
    private void aea$beforeBob(DeltaTracker delta, CallbackInfo ci) {
        aea$bobbingWorld = true;
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = BOB, shift = At.Shift.AFTER))
    private void aea$afterBob(DeltaTracker delta, CallbackInfo ci) {
        aea$bobbingWorld = false;
    }

    @WrapOperation(method = "bobView", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void aea$scaleBob(PoseStack pose, float x, float y, float z, Operation<Void> original, @Local(argsOnly = true) float partialTick) {
        float scale = aea$bobbingWorld ? ExtraScales.viewBobbing(minecraft.getCameraEntity(), partialTick) : 1.0F;
        original.call(pose, x * scale, y * scale, z * scale);
    }
}
