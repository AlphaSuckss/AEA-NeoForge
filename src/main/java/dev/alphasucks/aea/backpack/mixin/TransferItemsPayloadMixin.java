package dev.alphasucks.aea.backpack.mixin;

import dev.alphasucks.aea.backpack.OpenBackpack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.p3pp3rf1y.sophisticatedcore.network.TransferItemsPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The "move everything" buttons do nothing in a read-only backpack. */
@Mixin(value = TransferItemsPayload.class, remap = false)
public abstract class TransferItemsPayloadMixin {
    @Inject(method = "handlePayload", at = @At("HEAD"), cancellable = true)
    private static void aea$readOnly(TransferItemsPayload payload, IPayloadContext context, CallbackInfo ci) {
        if (OpenBackpack.readOnly(context.player().containerMenu)) ci.cancel();
    }
}
