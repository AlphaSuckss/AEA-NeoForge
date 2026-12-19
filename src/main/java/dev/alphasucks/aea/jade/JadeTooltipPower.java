package dev.alphasucks.aea.jade;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * aea:modify_jade_tooltip (also sync:modify_jade_tooltip): changes the Jade tooltip others see when they look at the
 * holder. "entity_condition" is checked on the viewer; in "bientity_condition" the viewer is the actor and the holder
 * the target, as in Sync. Only the powers with the highest "priority" apply.
 */
public final class JadeTooltipPower extends PowerType<JadeTooltipPower.Config> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("aea", "modify_jade_tooltip");

    public record Config(JadeEdits edits, Optional<EntityCondition> entityCondition,
                         Optional<BiEntityCondition> bientityCondition) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            JadeEdits.MAP_CODEC.forGetter(Config::edits),
            LoggedOptionalField.strict("entity_condition", EntityCondition.CODEC).forGetter(Config::entityCondition),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Config::bientityCondition)
        ).apply(i, Config::new));
    }
}
