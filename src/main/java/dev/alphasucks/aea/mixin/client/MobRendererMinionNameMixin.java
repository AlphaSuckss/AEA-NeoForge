package dev.alphasucks.aea.mixin.client;

import dev.overgrown.apoli.entity.summon.MinionEntity;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A named minion only gets a name tag with "name_visible"; vanilla would also show it while it's looked at. */
@Mixin(MobRenderer.class)
public abstract class MobRendererMinionNameMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Mob;)Z", at = @At("HEAD"), cancellable = true)
    private void aea$hideMinionName(Mob entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof MinionEntity && !entity.isCustomNameVisible()) cir.setReturnValue(false);
    }
}
