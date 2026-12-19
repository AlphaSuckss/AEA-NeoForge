package dev.alphasucks.aea.dummy.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alphasucks.aea.dummy.DummyPowers;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierOperation;
import dev.overgrown.apoli.power.builtin.ModifyDamageHandler;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * For hits on a target dummy with aeaDummyPowers at 2 or more: works out what each modify_damage power added by
 * applying the modifiers again without it. Nothing extra runs for any other hit.
 */
@Mixin(value = ModifyDamageHandler.class, remap = false)
public abstract class ModifyDamageSharesMixin {
    @WrapOperation(method = "modifyAmount", at = @At(value = "INVOKE",
        target = "Ldev/overgrown/apoli/power/builtin/ModifyDamageHandler;applyModifiers(FLjava/util/List;Ljava/util/List;)F"))
    private static float aea$shares(float amount, List<?> matches, List<?> transfers, Operation<Float> original,
                                    @Local(argsOnly = true, ordinal = 1) LivingEntity target) {
        if (matches.isEmpty() || !DummyPowers.wantsShares(target)) return original.call(amount, matches, transfers);
        List<?> clean = transfers == null ? null : new ArrayList<>(transfers);
        float result = original.call(amount, matches, transfers);
        List<DummyPowers.Share> shares = new ArrayList<>(matches.size());
        for (int i = 0; i < matches.size(); i++) {
            List<Object> without = new ArrayList<>(matches);
            without.remove(i);
            float rest = original.call(amount, without, clean == null ? null : new ArrayList<>(clean));
            MatchAccessor match = (MatchAccessor) matches.get(i);
            float added = result - rest;
            String label = multiplies(match.aea$cfg().allModifiers()) && rest != 0
                ? "x" + DummyPowers.number(result / rest)
                : (added >= 0 ? "+" : "") + DummyPowers.number(added);
            shares.add(new DummyPowers.Share(match.aea$powerId(), match.aea$holder(), label, added));
        }
        DummyPowers.shares(target, shares, amount, result);
        return result;
    }

    private static boolean multiplies(List<AttributeModifier> modifiers) {
        boolean any = false;
        for (AttributeModifier modifier : modifiers) {
            String name = modifier.operation().name();
            if (name.contains("MULTIPLY") || name.contains("DIVIDE")) any = true;
            else return false;
        }
        return any;
    }
}
