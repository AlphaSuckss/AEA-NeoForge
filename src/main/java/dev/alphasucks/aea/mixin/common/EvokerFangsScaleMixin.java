package dev.alphasucks.aea.mixin.common;

import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.EvokerFangs;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EvokerFangs.class)
public abstract class EvokerFangsScaleMixin {
    @Inject(method = "setOwner(Lnet/minecraft/world/entity/LivingEntity;)V", at = @At("TAIL"))
    private void aea$scaleFangs(@Nullable LivingEntity owner, CallbackInfo ci) {
        ExtraScales.shot((EvokerFangs) (Object) this, owner);
    }
}
