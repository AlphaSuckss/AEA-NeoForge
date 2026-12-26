package dev.alphasucks.aea.boost;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;

import java.util.Optional;

/**
 * aea:minecart_speed: sets a minecart's top speed on rails, in blocks a second, for duration ticks or until set again.
 * Run on a minecart, or on an entity riding one. Kept in the cart's saved data, so it lasts through a restart.
 */
public final class MinecartSpeedAction implements ActionType<EntityCtx, MinecartSpeedAction.Cfg> {
    public static final String SPEED = "aea:minecart_speed";
    public static final String UNTIL = "aea:minecart_speed_until";
    /** Vanilla moves a cart at most 2 blocks a tick, whatever the cap. */
    public static final float MAX = 40.0F;

    public record Cfg(float maxSpeed, Optional<Integer> duration) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0.0F, MAX).fieldOf("max_speed").forGetter(Cfg::maxSpeed),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("duration").forGetter(Cfg::duration)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        if (entity == null || entity.level().isClientSide()) return;
        AbstractMinecart cart = entity instanceof AbstractMinecart self ? self
            : entity.getVehicle() instanceof AbstractMinecart vehicle ? vehicle : null;
        if (cart == null) return;
        CompoundTag data = cart.getPersistentData();
        data.putFloat(SPEED, cfg.maxSpeed() / 20.0F);
        if (cfg.duration().isPresent()) data.putLong(UNTIL, cart.level().getGameTime() + cfg.duration().get());
        else data.remove(UNTIL);
    }

    /** The cart's top speed on rails in blocks a tick, or NaN when none is set or it ran out. */
    public static double speedOf(AbstractMinecart cart) {
        CompoundTag data = cart.getPersistentData();
        if (!data.contains(SPEED)) return Double.NaN;
        if (data.contains(UNTIL) && cart.level().getGameTime() >= data.getLong(UNTIL)) {
            data.remove(SPEED);
            data.remove(UNTIL);
            return Double.NaN;
        }
        return data.getFloat(SPEED);
    }
}
