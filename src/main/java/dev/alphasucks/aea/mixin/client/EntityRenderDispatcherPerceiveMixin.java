package dev.alphasucks.aea.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alphasucks.aea.perceive.client.PerceiveClient;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * aea:perceive_as: draws the stand-in in the entity's place. Runs after Apoli's prevent_entity_render (800), so hidden
 * entities stay hidden, and before its disguises (900), so what the viewer perceives wins over a disguise.
 */
@OnlyIn(Dist.CLIENT)
@Mixin(value = EntityRenderDispatcher.class, priority = 850)
public abstract class EntityRenderDispatcherPerceiveMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void aea$perceive(E entity, double x, double y, double z, float yaw, float partialTick,
                                                 PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (PerceiveClient.inUse() && PerceiveClient.draw((EntityRenderDispatcher) (Object) this, entity, x, y, z, yaw,
            partialTick, pose, buffers, light)) {
            ci.cancel();
        }
    }
}
