package dev.alphasucks.aea.mixin.common;

import dev.overgrown.apoli.scale.ScaleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ScaleType.class)
public interface ScaleTypeInvoker {
    @Invoker("multipliedBy")
    ScaleType aea$multipliedBy(ScaleType... parents);
}
