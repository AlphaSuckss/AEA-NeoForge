package dev.alphasucks.aea.compat.legacy.mixin;

import dev.alphasucks.aea.compat.legacy.LegacyShapes;
import dev.overgrown.apoli.power.builtin.CreativeFlightPower;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An inactive creative_flight power would take away the flight a flying Identity/Walkers shape gives. */
@Mixin(value = CreativeFlightPower.class, remap = false)
public abstract class CreativeFlightShapeMixin {
    @Inject(method = "sync", at = @At("HEAD"), cancellable = true)
    private static void aea$shapeFlies(LivingEntity owner, CallbackInfo ci) {
        if (owner instanceof Player p && LegacyShapes.flies(p)) ci.cancel();
    }
}
