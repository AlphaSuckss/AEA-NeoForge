package dev.alphasucks.aea.weather;

import dev.overgrown.apoli.data.expr.ExprVars;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;

import java.util.function.ToDoubleFunction;

/**
 * Number expression variables for the weather timers. The server keeps these and doesn't send them, so they are 0 in
 * anything a client works out itself.
 */
public final class WeatherVars {
    private static final int CLEAR = 0, RAIN = 1, THUNDER = 2;

    private WeatherVars() {}

    public static void register() {
        add("weather_clear_time", w -> w.data.getClearWeatherTime());
        add("weather_rain_time", w -> w.data.getRainTime());
        add("weather_thunder_time", w -> w.data.getThunderTime());
        add("weather_now", World::now);
        add("weather_next", World::next);
        add("weather_time_left", World::timeLeft);
    }

    private static void add(String name, ToDoubleFunction<World> value) {
        ExprVars.register(name, (entity, container, level, v) -> {
            World world = World.of(entity, level);
            return world == null ? 0 : value.applyAsDouble(world);
        });
    }

    /** Follows ServerLevel.advanceWeatherCycle. */
    private record World(ServerLevelData data, boolean cycles) {
        static World of(Entity entity, Level level) {
            MinecraftServer server = level != null ? level.getServer() : entity != null ? entity.getServer() : null;
            if (server == null) return null;
            return new World(server.getWorldData().overworldData(), server.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE));
        }

        private static int kind(boolean raining, boolean thundering) {
            return !raining ? CLEAR : thundering ? THUNDER : RAIN;
        }

        int now() {
            return kind(data.isRaining(), data.isThundering());
        }

        /** While a set clear time runs, both timers are held at 1, so rain and thunder start together when it ends. */
        private boolean heldClear() {
            return data.getClearWeatherTime() > 0;
        }

        /** Thunder only shows while it rains, so in clear weather the rain timer alone decides the next change. */
        private boolean thunderFirst() {
            return data.isRaining() && data.getThunderTime() > 0 && data.getThunderTime() < data.getRainTime();
        }

        /** A timer at 0 gets a new random length on the next tick, so there is nothing to read yet. */
        int timeLeft() {
            if (!cycles) return 0;
            if (heldClear()) return data.getClearWeatherTime() + 1;
            return thunderFirst() ? data.getThunderTime() : data.getRainTime();
        }

        int next() {
            if (!cycles) return now();
            if (heldClear()) return THUNDER;
            if (thunderFirst()) return kind(true, !data.isThundering());
            int rain = data.getRainTime(), thunder = data.getThunderTime();
            boolean thundering = thunder > 0 && thunder <= rain ? !data.isThundering() : data.isThundering();
            return kind(!data.isRaining(), thundering);
        }
    }
}
