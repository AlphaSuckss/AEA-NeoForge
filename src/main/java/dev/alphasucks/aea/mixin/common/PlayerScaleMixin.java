package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.scale.ExtraScales;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Players replace these methods, so Apoli's motion hook on LivingEntity never runs for them. */
@Mixin(Player.class)
public abstract class PlayerScaleMixin {
    @ModifyReturnValue(method = "getSpeed()F", at = @At("RETURN"))
    private float aea$scaleSpeed(float original) {
        return original * ExtraScales.motion((Player) (Object) this);
    }

    @ModifyReturnValue(method = "getFlyingSpeed()F", at = @At("RETURN"))
    private float aea$scaleAirSpeed(float original) {
        Player self = (Player) (Object) this;
        boolean flying = self.getAbilities().flying && !self.isPassenger();
        return original * (flying ? ExtraScales.flight(self) : ExtraScales.motion(self));
    }

    @ModifyReturnValue(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("RETURN"))
    private @Nullable ItemEntity aea$scaleDrop(@Nullable ItemEntity item) {
        ExtraScales.dropped(item, (Player) (Object) this);
        return item;
    }
}
