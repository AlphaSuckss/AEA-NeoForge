package dev.alphasucks.aea.mixin.client;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** For aea:perceive_as "sounds": a mob's idle sound. */
@Mixin(Mob.class)
public interface MobSoundsInvoker {
    @Invoker("getAmbientSound")
    SoundEvent aea$getAmbientSound();
}
