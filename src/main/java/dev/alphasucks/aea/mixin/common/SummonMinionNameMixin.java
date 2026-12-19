package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.alphasucks.aea.minion.MinionNames;
import dev.overgrown.apoli.action.builtin.entity.SummonMinionAction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Names a minion summoned by aea:summon_minion before it joins the world, so the name is there from the start. */
@Mixin(value = SummonMinionAction.class, remap = false)
public abstract class SummonMinionNameMixin {
    @WrapOperation(method = "run(Ldev/overgrown/apoli/action/builtin/entity/SummonMinionAction$Cfg;Ldev/overgrown/apoli/condition/context/EntityCtx;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aea$nameMinion(ServerLevel level, Entity minion, Operation<Boolean> original) {
        MinionNames.apply(minion);
        return original.call(level, minion);
    }
}
