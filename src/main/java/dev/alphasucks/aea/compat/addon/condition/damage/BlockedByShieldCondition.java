package dev.alphasucks.aea.compat.addon.condition.damage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.mixin.common.LivingEntityDamageAccessor;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.DamageCtx;
import dev.overgrown.apoli.data.Comparison;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

import java.util.Stack;

/**
 * {@code aea:blocked_by_shield} (damage): whether a shield took this hit, and how much of it. The game decides that after
 * the incoming damage is worked out, so it is only known from then until the hit is over.
 */
public final class BlockedByShieldCondition implements ConditionType<DamageCtx, BlockedByShieldCondition.Cfg> {
    public record Cfg(Comparison comparison, float compareTo) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Comparison.CODEC.optionalFieldOf("comparison", Comparison.GREATER).forGetter(Cfg::comparison),
            Codec.FLOAT.optionalFieldOf("compare_to", 0f).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg c, DamageCtx ctx) {
        if (ctx.target() == null) return false;
        // A hit can set off another on the same entity, so the newest entry for this source is the one being asked about.
        Stack<DamageContainer> hits = ((LivingEntityDamageAccessor) ctx.target()).aea$getDamageContainers();
        float blocked = 0;
        for (int i = hits.size() - 1; i >= 0; i--) {
            if (hits.get(i).getSource() != ctx.source()) continue;
            blocked = hits.get(i).getBlockedDamage();
            break;
        }
        return c.comparison.compare(blocked, c.compareTo);
    }
}
