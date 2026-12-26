package dev.alphasucks.aea.boost;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.BlockCtx;
import net.minecraft.server.level.ServerLevel;

/** aea:extra_block_ticks: one block entity ticks extra_ticks more times each tick, for duration ticks. */
public final class ExtraBlockTicksAction implements ActionType<BlockCtx, ExtraBlockTicksAction.Cfg> {
    public record Cfg(int extraTicks, int duration) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 64).optionalFieldOf("extra_ticks", 1).forGetter(Cfg::extraTicks),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("duration", 20).forGetter(Cfg::duration)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, BlockCtx ctx) {
        if (ctx.level() instanceof ServerLevel level) BlockTickBoosts.boost(level, ctx.pos(), cfg.extraTicks(), cfg.duration());
    }
}
