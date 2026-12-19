package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.alphasucks.aea.compat.addon.power.ModifyDurabilityLossPower;
import dev.overgrown.apoli.power.PowerLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** {@code aea:modify_durability_loss}. Every durability loss goes through this overload. */
@Mixin(ItemStack.class)
public abstract class ItemStackDurabilityMixin {
    @WrapOperation(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I"))
    private int aea$modifyDurabilityLoss(ServerLevel level, ItemStack stack, int loss, Operation<Integer> original,
                                         @Local(argsOnly = true) @Nullable LivingEntity holder,
                                         @Share("changed") LocalRef<List<ModifyDurabilityLossPower.Config>> changed) {
        if (!PowerLookup.holdsType(holder, ModifyDurabilityLossPower.ID)) return original.call(level, stack, loss);
        List<ModifyDurabilityLossPower.Config> list = new ArrayList<>();
        changed.set(list);
        int before = ModifyDurabilityLossPower.modify(holder, stack, loss, true, list);
        if (before <= 0) return 0;
        return ModifyDurabilityLossPower.modify(holder, stack, original.call(level, stack, before), false, list);
    }

    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
        at = @At("RETURN"))
    private void aea$afterDurabilityLoss(int loss, ServerLevel level, @Nullable LivingEntity holder, Consumer<Item> onBroken, CallbackInfo ci,
                                         @Share("changed") LocalRef<List<ModifyDurabilityLossPower.Config>> changed) {
        List<ModifyDurabilityLossPower.Config> list = changed.get();
        if (list != null && !list.isEmpty()) ModifyDurabilityLossPower.runActions(holder, (ItemStack) (Object) this, list);
    }
}
