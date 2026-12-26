package dev.alphasucks.aea.mixin.common;

import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
public abstract class ProjectileScaleMixin {
    @Inject(method = "setOwner(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void aea$scaleShot(@Nullable Entity owner, CallbackInfo ci) {
        ExtraScales.shot((Projectile) (Object) this, owner);
    }
}
