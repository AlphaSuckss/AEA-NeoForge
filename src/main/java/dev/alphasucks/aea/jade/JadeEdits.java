package dev.alphasucks.aea.jade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.data.TextComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/** The changes a Jade tooltip power makes. Shared by aea:modify_jade_tooltip and aea:modify_jade_view. */
public record JadeEdits(boolean hideTooltip, Optional<Component> displayName, boolean hideHealth, boolean hideArmor,
                        boolean hidePotionEffects, boolean hideModName, List<Component> lines, Optional<ItemStack> icon,
                        int priority) {
    private static final Codec<List<Component>> LINES = Codec.either(TextComponent.CODEC, TextComponent.CODEC.listOf())
        .xmap(e -> e.map(List::of, l -> l), l -> l.size() == 1 ? com.mojang.datafixers.util.Either.left(l.get(0)) : com.mojang.datafixers.util.Either.right(l));

    /** An item id, or a full stack object. */
    public static final Codec<ItemStack> ICON = Codec.either(
        net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec(), ItemStack.CODEC
    ).xmap(e -> e.map(ItemStack::new, s -> s), s -> com.mojang.datafixers.util.Either.right(s));

    public static final MapCodec<JadeEdits> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.BOOL.optionalFieldOf("hide_tooltip", false).forGetter(JadeEdits::hideTooltip),
        LoggedOptionalField.of("display_name", TextComponent.CODEC).forGetter(JadeEdits::displayName),
        Codec.BOOL.optionalFieldOf("hide_health", false).forGetter(JadeEdits::hideHealth),
        Codec.BOOL.optionalFieldOf("hide_armor", false).forGetter(JadeEdits::hideArmor),
        Codec.BOOL.optionalFieldOf("hide_potion_effects", false).forGetter(JadeEdits::hidePotionEffects),
        Codec.BOOL.optionalFieldOf("hide_mod_name", false).forGetter(JadeEdits::hideModName),
        LINES.optionalFieldOf("lines", List.of()).forGetter(JadeEdits::lines),
        ICON.optionalFieldOf("icon").forGetter(JadeEdits::icon),
        Codec.INT.optionalFieldOf("priority", 0).forGetter(JadeEdits::priority)
    ).apply(i, JadeEdits::new));
}
