package dev.alphasucks.aea.transfer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.compat.Reg;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.ActionTypes;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

/**
 * aea:transfer_items, as an entity action (within the entity) and a bi-entity action ({@code "mode"}: {@code "give"}
 * moves from the actor to the target, {@code "steal"} from the target to the actor).
 */
public final class TransferTypes {
    private TransferTypes() {}

    public static void register() {
        Reg.action(ActionTypes.ENTITY, "aea:transfer_items", new Self());
        Reg.action(ActionTypes.BI_ENTITY, "aea:transfer_items", new Between());
    }

    public static final class Self implements ActionType<EntityCtx, Self.Cfg> {
        public record Cfg(Transfer.Spec spec, Optional<EntityAction> successAction, Optional<EntityAction> failAction) {}

        @Override
        public MapCodec<Cfg> codec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                Transfer.Spec.MAP_CODEC.forGetter(Cfg::spec),
                LoggedOptionalField.of("success_action", EntityAction.CODEC).forGetter(Cfg::successAction),
                LoggedOptionalField.of("fail_action", EntityAction.CODEC).forGetter(Cfg::failAction)
            ).apply(i, Cfg::new));
        }

        @Override
        public void run(Cfg cfg, EntityCtx ctx) {
            LivingEntity entity = ctx.living();
            if (entity == null || entity.level().isClientSide()) return;
            int moved = Transfer.run(cfg.spec, entity, entity, entity);
            (moved > 0 ? cfg.successAction : cfg.failAction).ifPresent(a -> a.run(ctx));
        }
    }

    public enum Mode implements StringRepresentable {
        GIVE("give"), STEAL("steal");
        public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);
        private final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final class Between implements ActionType<BiEntityCtx, Between.Cfg> {
        public record Cfg(Transfer.Spec spec, Mode mode, Optional<BiEntityAction> successAction, Optional<BiEntityAction> failAction) {}

        @Override
        public MapCodec<Cfg> codec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                Transfer.Spec.MAP_CODEC.forGetter(Cfg::spec),
                Mode.CODEC.optionalFieldOf("mode", Mode.GIVE).forGetter(Cfg::mode),
                LoggedOptionalField.of("success_action", BiEntityAction.CODEC).forGetter(Cfg::successAction),
                LoggedOptionalField.of("fail_action", BiEntityAction.CODEC).forGetter(Cfg::failAction)
            ).apply(i, Cfg::new));
        }

        @Override
        public void run(Cfg cfg, BiEntityCtx ctx) {
            LivingEntity actor = ctx.livingActor();
            LivingEntity target = ctx.livingTarget();
            if (actor == null || target == null || actor.level().isClientSide()) return;
            int moved = cfg.mode == Mode.GIVE
                ? Transfer.run(cfg.spec, actor, target, actor)
                : Transfer.run(cfg.spec, target, actor, actor);
            (moved > 0 ? cfg.successAction : cfg.failAction).ifPresent(a -> a.run(ctx));
        }
    }
}
