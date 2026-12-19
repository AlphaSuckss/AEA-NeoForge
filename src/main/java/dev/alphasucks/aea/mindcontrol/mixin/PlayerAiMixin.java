package dev.alphasucks.aea.mindcontrol.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.mindcontrol.MindControl;
import dev.overgrown.apoli.mobai.PlayerAi;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Apoli's mob_ai lets go of a player who is being mind controlled. */
@Mixin(value = PlayerAi.class, remap = false)
public abstract class PlayerAiMixin {
    @ModifyReturnValue(method = "possessed", at = @At("RETURN"))
    private static boolean aea$mindControlled(boolean possessed, ServerPlayer player) {
        return possessed || MindControl.isControlled(player);
    }
}
