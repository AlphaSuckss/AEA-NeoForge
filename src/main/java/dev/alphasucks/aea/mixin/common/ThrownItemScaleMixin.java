package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.sugar.Local;
import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Items thrown by villagers, piglins and allays. */
@Mixin(BehaviorUtils.class)
public abstract class ThrownItemScaleMixin {
    @ModifyArg(method = "throwItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;F)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static Entity aea$scaleThrown(Entity item, @Local(argsOnly = true) LivingEntity thrower) {
        ExtraScales.dropped(item, thrower);
        return item;
    }
}
