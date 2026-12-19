package dev.alphasucks.aea.jade;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.FluidCondition;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Optional;

/**
 * aea:modify_jade_view: changes the Jade tooltips the holder sees, on entities, blocks and fluids. "targets" says which
 * kinds; the conditions narrow it down. In "bientity_condition" the holder is the actor and the entity looked at the
 * target.
 */
public final class JadeViewPower extends PowerType<JadeViewPower.Config> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("aea", "modify_jade_view");

    public enum Target implements StringRepresentable {
        ENTITY("entity"), BLOCK("block"), FLUID("fluid");
        public static final Codec<Target> CODEC = StringRepresentable.fromEnum(Target::values);
        public static final Codec<List<Target>> LIST = Codec.either(CODEC, CODEC.listOf()).xmap(
            e -> e.map(List::of, l -> l), l -> l.size() == 1 ? Either.left(l.get(0)) : Either.right(l));
        private final String name;

        Target(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Config(JadeEdits edits, List<Target> targets, Optional<EntityCondition> entityCondition,
                         Optional<BiEntityCondition> bientityCondition, Optional<BlockCondition> blockCondition,
                         Optional<FluidCondition> fluidCondition) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            JadeEdits.MAP_CODEC.forGetter(Config::edits),
            Target.LIST.optionalFieldOf("targets", List.of(Target.ENTITY, Target.BLOCK, Target.FLUID)).forGetter(Config::targets),
            LoggedOptionalField.strict("entity_condition", EntityCondition.CODEC).forGetter(Config::entityCondition),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
            LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(Config::blockCondition),
            LoggedOptionalField.strict("fluid_condition", FluidCondition.CODEC).forGetter(Config::fluidCondition)
        ).apply(i, Config::new));
    }
}
