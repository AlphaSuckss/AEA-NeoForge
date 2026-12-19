package dev.alphasucks.aea.mixin.common;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Stack;

/** The hits an entity is taking right now, innermost last. */
@Mixin(LivingEntity.class)
public interface LivingEntityDamageAccessor {
    @Accessor("damageContainers")
    Stack<DamageContainer> aea$getDamageContainers();
}
