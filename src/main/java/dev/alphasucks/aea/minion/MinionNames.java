package dev.alphasucks.aea.minion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.AEA;
import dev.alphasucks.aea.compat.Reg;
import dev.overgrown.apoli.strings.StrFill;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.ActionTypes;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.TextComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

/**
 * aea:summon_minion: apoli:summon_minion plus "name" (text, filled with the summoner's strings) and "name_visible"
 * (false: the name shows in Jade, death messages and chat, but there's no name tag over the minion, even when looked
 * at). The name is set before the minion is added to the world.
 */
public final class MinionNames {
    private MinionNames() {}

    private record Pending(Component name, boolean visible) {}

    private static final ThreadLocal<Pending> PENDING = new ThreadLocal<>();

    /** Called by the summon mixin with the new minion, just before it joins the world. */
    public static void apply(Entity minion) {
        Pending pending = PENDING.get();
        PENDING.remove();
        if (pending == null) return;
        minion.setCustomName(pending.name);
        minion.setCustomNameVisible(pending.visible);
    }

    public static void register() {
        var entry = ActionTypes.ENTITY.view().get(ResourceLocation.parse("apoli:summon_minion"));
        if (entry == null) {
            AEA.LOGGER.warn("[AEA] apoli:summon_minion not found; aea:summon_minion is off");
            return;
        }
        Reg.action(ActionTypes.ENTITY, "aea:summon_minion", wrap(entry.type()));
    }

    private static <C> ActionType<EntityCtx, Named<C>> wrap(ActionType<EntityCtx, C> base) {
        return new ActionType<>() {
            @Override
            public MapCodec<Named<C>> codec() {
                return RecordCodecBuilder.mapCodec(i -> i.group(
                    base.codec().forGetter(Named::base),
                    LoggedOptionalField.of("name", TextComponent.CODEC).forGetter(Named::name),
                    Codec.BOOL.optionalFieldOf("name_visible", false).forGetter(Named::nameVisible)
                ).apply(i, Named::new));
            }

            @Override
            public void run(Named<C> cfg, EntityCtx ctx) {
                if (cfg.name.isEmpty()) {
                    base.run(cfg.base, ctx);
                    return;
                }
                PENDING.set(new Pending(StrFill.component(cfg.name.get(), ctx.entity()), cfg.nameVisible));
                try {
                    base.run(cfg.base, ctx);
                } finally {
                    PENDING.remove();
                }
            }
        };
    }

    public record Named<C>(C base, Optional<Component> name, boolean nameVisible) {}
}
