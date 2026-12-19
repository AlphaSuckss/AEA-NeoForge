package dev.alphasucks.aea.perceive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * aea:perceive_as (alias aea:modify_entity_render). Only the holder sees the entities that pass the conditions drawn as
 * "entity_type" (with "nbt" on it). Leaving "entity_type" out keeps their own type, for only
 * a new "scale" or "name". With "sounds" the holder also hears what they're perceived as. Everyone else sees them as
 * they are, and their hitboxes don't change. In the bi-entity condition the holder is the actor and the entity being
 * drawn is the target.
 */
public final class PerceiveAsPower extends PowerType<PerceiveAsPower.Config> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("aea", "perceive_as");

    public record Config(Optional<EntityType<?>> type, Optional<CompoundTag> nbt,
                         Optional<EntityCondition> entityCondition, Optional<BiEntityCondition> bientityCondition,
                         float scale, Optional<Component> name, boolean sounds) {
        /** The type it's drawn as, or null to keep its own. */
        public @Nullable EntityType<?> entityType() {
            return type.orElse(null);
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().optionalFieldOf("entity_type").forGetter(Config::type),
            CompoundTag.CODEC.optionalFieldOf("nbt").forGetter(Config::nbt),
            LoggedOptionalField.strict("entity_condition", EntityCondition.CODEC).forGetter(Config::entityCondition),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition),
            Codec.floatRange(0.01F, 16.0F).optionalFieldOf("scale", 1.0F).forGetter(Config::scale),
            LoggedOptionalField.of("name", TextComponent.CODEC).forGetter(Config::name),
            Codec.BOOL.optionalFieldOf("sounds", false).forGetter(Config::sounds)
        ).apply(i, Config::new));
    }
}
