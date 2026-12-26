package dev.alphasucks.aea.compat.origins.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Dynamic;
import dev.overgrown.apoli.codec.ApoliOps;
import dev.overgrown.origins.origin.OriginLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Origins reads origin files without the game's registries, so an icon with enchantments, banner patterns or an armor trim
 * lost all its item data. Apoli reads powers with them; do the same here.
 */
@Mixin(OriginLoader.class)
public abstract class OriginLoaderMixin {
    @ModifyExpressionValue(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
        at = @At(value = "NEW", target = "(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/Dynamic;", ordinal = 1))
    private Dynamic<?> aea$withRegistries(Dynamic<?> data) {
        return ApoliOps.attach(data);
    }
}
