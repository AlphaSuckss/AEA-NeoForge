package dev.alphasucks.aea.dummy.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.alphasucks.aea.dummy.DummyPowers;
import net.mehvahdjukaar.dummmmmmy.common.TargetDummyEntity;
import net.mehvahdjukaar.dummmmmmy.network.ClientBoundDamageNumberMessage;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sends the aeaDummyPowers lines just before each damage number, so the client has them when the number appears. */
@Mixin(value = TargetDummyEntity.class, remap = false)
public abstract class TargetDummyEntityMixin {
    @Inject(method = "showDamageAndAnimationsToClients", at = @At("HEAD"))
    private void aea$begin(float damage, DamageSource source, CallbackInfo ci) {
        DummyPowers.begin((TargetDummyEntity) (Object) this, damage, source);
    }

    @Inject(method = "showDamageAndAnimationsToClients", at = @At("RETURN"))
    private void aea$end(float damage, DamageSource source, CallbackInfo ci) {
        DummyPowers.end();
    }

    @WrapOperation(method = "showDamageAndAnimationsToClients", at = @At(value = "INVOKE",
        target = "Lnet/mehvahdjukaar/moonlight/api/platform/network/NetworkHelper;sendToClientPlayer(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"))
    private void aea$send(ServerPlayer player, CustomPacketPayload message, Operation<Void> original) {
        if (message instanceof ClientBoundDamageNumberMessage number) DummyPowers.sent(player, number.isCrit());
        original.call(player, message);
    }
}
