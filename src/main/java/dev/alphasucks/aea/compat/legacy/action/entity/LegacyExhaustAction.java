package dev.alphasucks.aea.compat.legacy.action.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.world.entity.player.Player;

/**
 * {@code apoli:exhaust} as Apoli 2.9 ran it: straight onto the hunger bar. Overgrown's goes through
 * {@code modify_exhaustion}, so a pack that stops ordinary exhaustion and drains hunger with this action got no drain at all.
 */
public final class LegacyExhaustAction implements ActionType<EntityCtx, LegacyExhaustAction.Cfg> {
    public record Cfg(float amount) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.fieldOf("amount").forGetter(Cfg::amount)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!ctx.level().isClientSide() && ctx.raw() instanceof Player p) p.getFoodData().addExhaustion(cfg.amount);
    }
}
