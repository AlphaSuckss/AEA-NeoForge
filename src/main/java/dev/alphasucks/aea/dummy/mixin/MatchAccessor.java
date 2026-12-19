package dev.alphasucks.aea.dummy.mixin;

import dev.overgrown.apoli.power.builtin.ModifyDamagePower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "dev.overgrown.apoli.power.builtin.ModifyDamageHandler$Match", remap = false)
public interface MatchAccessor {
    @Accessor("powerId") ResourceLocation aea$powerId();
    @Accessor("cfg") ModifyDamagePower.Config aea$cfg();
    @Accessor("holder") LivingEntity aea$holder();
}
