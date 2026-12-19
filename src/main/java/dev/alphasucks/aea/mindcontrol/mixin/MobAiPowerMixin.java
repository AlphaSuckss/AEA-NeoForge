package dev.alphasucks.aea.mindcontrol.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.mindcontrol.MindControlled;
import dev.overgrown.apoli.mobai.MobAiPower;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Apoli's mob_ai pauses while its mob is mind controlled, as it does while the mob is possessed. */
@Mixin(value = MobAiPower.class, remap = false)
public abstract class MobAiPowerMixin {
    @ModifyReturnValue(method = "controlled", at = @At("RETURN"))
    private static boolean aea$mindControlled(boolean controlled, Mob mob) {
        return controlled || ((MindControlled) mob).aea$mindControlled();
    }
}
