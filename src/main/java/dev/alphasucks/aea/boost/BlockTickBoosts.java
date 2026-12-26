package dev.alphasucks.aea.boost;

import dev.alphasucks.aea.AEA;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Block entities given extra ticks by aea:extra_block_ticks. After each level tick, every boosted block entity runs its
 * ticker again as many times as asked, until its time is up. Boosts are not saved and end when the world closes.
 */
public final class BlockTickBoosts {
    private BlockTickBoosts() {}

    private record Boost(int extra, long until) {}

    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Boost>> BOOSTS = new WeakHashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() instanceof ServerLevel level) tick(level);
        });
    }

    /** Gives the block entity at pos this many extra ticks each tick for duration ticks. 0 extra ticks ends a boost. */
    public static void boost(ServerLevel level, BlockPos pos, int extra, int duration) {
        if (extra <= 0 || duration <= 0) {
            Long2ObjectOpenHashMap<Boost> boosts = BOOSTS.get(level);
            if (boosts != null) boosts.remove(pos.asLong());
            return;
        }
        BOOSTS.computeIfAbsent(level, key -> new Long2ObjectOpenHashMap<>())
            .put(pos.asLong(), new Boost(extra, level.getGameTime() + duration));
    }

    private static void tick(ServerLevel level) {
        Long2ObjectOpenHashMap<Boost> boosts = BOOSTS.get(level);
        if (boosts == null || boosts.isEmpty()) return;
        long now = level.getGameTime();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        ObjectIterator<Long2ObjectMap.Entry<Boost>> it = boosts.long2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Long2ObjectMap.Entry<Boost> entry = it.next();
            Boost boost = entry.getValue();
            if (now >= boost.until) {
                it.remove();
                continue;
            }
            pos.set(entry.getLongKey());
            if (!level.shouldTickBlocksAt(pos)) continue;
            if (!run(level, pos.immutable(), boost.extra)) it.remove();
        }
    }

    /** Runs the block entity's ticker; false when there is nothing left to tick there. */
    private static boolean run(ServerLevel level, BlockPos pos, int times) {
        for (int k = 0; k < times; k++) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity == null || blockEntity.isRemoved()) return false;
            BlockState state = level.getBlockState(pos);
            BlockEntityTicker<BlockEntity> ticker = ticker(level, state, blockEntity);
            if (ticker == null) return false;
            try {
                ticker.tick(level, pos, state, blockEntity);
            } catch (RuntimeException ex) {
                AEA.LOGGER.error("[AEA] aea:extra_block_ticks stopped for {} at {}: its tick failed", blockEntity.getType(), pos, ex);
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static BlockEntityTicker<BlockEntity> ticker(ServerLevel level, BlockState state, BlockEntity blockEntity) {
        return (BlockEntityTicker<BlockEntity>) state.getTicker(level, blockEntity.getType());
    }
}
