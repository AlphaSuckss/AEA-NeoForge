package dev.alphasucks.aea.mixin.client;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** For aea:perceive_as "sounds": which sounds an entity makes, to swap them for its stand-in's. */
@Mixin(LivingEntity.class)
public interface LivingEntitySoundsInvoker {
    @Invoker("getHurtSound")
    SoundEvent aea$getHurtSound(DamageSource source);

    @Invoker("getDeathSound")
    SoundEvent aea$getDeathSound();

    @Invoker("getSoundVolume")
    float aea$getSoundVolume();
}
