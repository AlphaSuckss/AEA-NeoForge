package dev.alphasucks.aea.dummy.mixin;

import dev.alphasucks.aea.dummy.client.DummyClient;
import net.mehvahdjukaar.dummmmmmy.network.ClientBoundDamageNumberMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the lines that came with a damage number to the number particle about to be made. */
@Mixin(value = ClientBoundDamageNumberMessage.class, remap = false)
public abstract class DamageNumberMessageMixin {
    @Shadow @Final private int entityID;

    @Inject(method = "handle", at = @At("HEAD"))
    private void aea$take(CallbackInfo ci) {
        DummyClient.take(entityID);
    }

    @Inject(method = "handle", at = @At("RETURN"))
    private void aea$clear(CallbackInfo ci) {
        DummyClient.clearNext();
    }
}
