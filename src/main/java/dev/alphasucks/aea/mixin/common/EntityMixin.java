package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.compat.sync.power.PreventSprintingParticlesPower;
import dev.alphasucks.aea.scale.ScaleSettings;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.scale.Scales;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @ModifyReturnValue(method = "canSpawnSprintParticle", at = @At("RETURN"))
    private boolean aea$noSprintParticles(boolean original) {
        return original && !PowerLookup.hasActive((Entity) (Object) this, PreventSprintingParticlesPower.ID);
    }

    @Inject(method = "load", at = @At("RETURN"))
    private void aea$loadScaleSettings(CompoundTag tag, CallbackInfo ci) {
        if (!tag.contains(ScaleSettings.NBT, Tag.TAG_COMPOUND)) return;
        Entity self = (Entity) (Object) this;
        ScaleSettings.orCreate(self).load(tag.getCompound(ScaleSettings.NBT));
        Scales.invalidate(self);
    }
}
