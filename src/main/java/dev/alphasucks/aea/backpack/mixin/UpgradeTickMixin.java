package dev.alphasucks.aea.backpack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alphasucks.aea.backpack.BackpackPowers;
import net.minecraft.world.entity.Entity;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** aea:modify_backpack_upgrade "disabled": the holder's backpacks skip those upgrades when they tick. */
@Mixin(value = BackpackItem.class, remap = false)
public abstract class UpgradeTickMixin {
    @ModifyExpressionValue(method = "inventoryTick", at = @At(value = "INVOKE",
        target = "Lnet/p3pp3rf1y/sophisticatedcore/upgrades/UpgradeHandler;getWrappersThatImplement(Ljava/lang/Class;)Ljava/util/List;"))
    private List<?> aea$disabled(List<?> upgrades, @Local(argsOnly = true) Entity entity) {
        return BackpackPowers.withoutDisabled(entity, upgrades);
    }
}
