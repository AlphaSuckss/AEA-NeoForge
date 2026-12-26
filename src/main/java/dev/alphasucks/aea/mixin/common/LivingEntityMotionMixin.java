package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The parts of moving that don't go through getSpeed, which Apoli scales. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMotionMixin {
    /** With a rider this comes from getSpeed, which is scaled already. */
    @ModifyReturnValue(method = "getFlyingSpeed()F", at = @At("RETURN"))
    private float aea$scaleAirSpeed(float original) {
        LivingEntity self = (LivingEntity) (Object) this;
        return self.getControllingPassenger() instanceof Player ? original : original * ExtraScales.motion(self);
    }

    /** Swimming in water and lava. */
    @ModifyExpressionValue(method = "travel", at = @At(value = "CONSTANT", args = "floatValue=0.02F"))
    private float aea$scaleSwimming(float original) {
        return original * ExtraScales.motion((LivingEntity) (Object) this);
    }

    /** The push forward from a sprinting jump. */
    @ModifyArg(method = "jumpFromGround", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private Vec3 aea$scaleSprintJump(Vec3 push) {
        float motion = ExtraScales.motion((LivingEntity) (Object) this);
        return motion == 1.0F ? push : push.scale(motion);
    }
}
