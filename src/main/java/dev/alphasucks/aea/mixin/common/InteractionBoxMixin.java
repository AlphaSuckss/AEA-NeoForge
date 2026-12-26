package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The server's check that a clicked entity is in reach. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class InteractionBoxMixin {
    @WrapOperation(method = "handleInteract", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private AABB aea$interactionBox(Entity entity, Operation<AABB> original) {
        return ExtraScales.interactionBox(entity, original.call(entity));
    }
}
