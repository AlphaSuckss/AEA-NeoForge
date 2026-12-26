package dev.alphasucks.aea.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Flying straight up and down. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerFlightMixin {
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "CONSTANT", args = "floatValue=3.0F"))
    private float aea$scaleVerticalFlight(float original) {
        return original * ExtraScales.flight((LocalPlayer) (Object) this);
    }
}
