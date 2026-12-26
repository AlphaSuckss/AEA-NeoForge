package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.boost.MinecartSpeedAction;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** aea:minecart_speed: the cart's own top speed on rails, in place of the rail's 8 blocks a second. */
@Mixin(AbstractMinecart.class)
public abstract class MinecartSpeedMixin {
    @ModifyReturnValue(method = "getMaxSpeedWithRail", at = @At("RETURN"))
    private double aea$speed(double original) {
        double speed = MinecartSpeedAction.speedOf((AbstractMinecart) (Object) this);
        return Double.isNaN(speed) ? original : speed;
    }
}
