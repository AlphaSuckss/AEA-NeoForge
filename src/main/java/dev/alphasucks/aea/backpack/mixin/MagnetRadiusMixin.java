package dev.alphasucks.aea.backpack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alphasucks.aea.backpack.BackpackPowers;
import net.minecraft.world.entity.Entity;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeWrapper;
import net.p3pp3rf1y.sophisticatedcore.upgrades.magnet.MagnetUpgradeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** aea:modify_backpack_upgrade "radius_modifier" on the magnet upgrade. */
@Mixin(value = MagnetUpgradeWrapper.class, remap = false)
public abstract class MagnetRadiusMixin {
    @ModifyExpressionValue(method = {"pickupItems", "pickupXpOrbs"}, at = @At(value = "INVOKE",
        target = "Lnet/p3pp3rf1y/sophisticatedcore/upgrades/magnet/MagnetUpgradeItem;getRadius()I"), require = 2)
    private int aea$radius(int radius, @Local(argsOnly = true) Entity entity) {
        return BackpackPowers.radius(entity, ((IUpgradeWrapper) this).getUpgradeStack(), radius);
    }
}
