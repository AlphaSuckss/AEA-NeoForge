package dev.alphasucks.aea.dummy.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.alphasucks.aea.dummy.client.DummyClient;
import net.mehvahdjukaar.dummmmmmy.client.DamageNumberParticle;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Draws the aeaDummyPowers lines under a damage number. */
@Mixin(value = DamageNumberParticle.class, remap = false)
public abstract class DamageNumberParticleMixin extends Particle {
    @Shadow private float fadeout;
    @Shadow private float prevFadeout;
    @Unique private List<Component> aea$lines;

    private DamageNumberParticleMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void aea$lines(CallbackInfo ci) {
        aea$lines = DummyClient.next();
        if (aea$lines != null) lifetime += 10;
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
    private void aea$draw(com.mojang.blaze3d.vertex.VertexConsumer consumer, Camera camera, float partialTicks, CallbackInfo ci,
                          @Local PoseStack pose, @Local MultiBufferSource.BufferSource buffer, @Local int light) {
        if (aea$lines == null) return;
        float alpha = Mth.lerp(partialTicks, prevFadeout, fadeout) * Math.min(1, (age + partialTicks) / 5F);
        DummyClient.draw(aea$lines, pose, buffer, light, alpha);
    }
}
