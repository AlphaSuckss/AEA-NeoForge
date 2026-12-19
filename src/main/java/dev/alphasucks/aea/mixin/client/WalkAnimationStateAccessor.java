package dev.alphasucks.aea.mixin.client;

import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** aea:perceive_as: copies the walk animation onto the stand-in. */
@Mixin(WalkAnimationState.class)
public interface WalkAnimationStateAccessor {
    @Accessor("speedOld")
    float aea$getSpeedOld();

    @Accessor("speedOld")
    void aea$setSpeedOld(float speedOld);

    @Accessor("position")
    void aea$setPosition(float position);
}
