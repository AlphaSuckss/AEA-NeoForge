package dev.alphasucks.aea.transfer;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.data.ItemSlot;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Which backpack: {@code "any"} (worn first), {@code "worn"}, {@code "carried"}, {@code "all"}, a slot such as
 * {@code "armor.chest"}, the id of an aea:backpack power, or an item condition the backpack has to pass.
 */
public record BackpackSelector(Kind kind, String text, @Nullable ItemSlot slot, @Nullable ResourceLocation power,
                               @Nullable ItemCondition condition) {
    public enum Kind { ANY, WORN, CARRIED, ALL, SLOT, POWER, CONDITION }

    public static final BackpackSelector ANY = new BackpackSelector(Kind.ANY, "any", null, null, null);
    public static final BackpackSelector ALL_BACKPACKS = new BackpackSelector(Kind.ALL, "all", null, null, null);

    private static DataResult<BackpackSelector> parse(String s) {
        return switch (s) {
            case "any" -> DataResult.success(ANY);
            case "worn" -> DataResult.success(new BackpackSelector(Kind.WORN, s, null, null, null));
            case "carried" -> DataResult.success(new BackpackSelector(Kind.CARRIED, s, null, null, null));
            case "all" -> DataResult.success(ALL_BACKPACKS);
            default -> {
                DataResult<ItemSlot> slot = ItemSlot.parse(s);
                if (slot.result().isPresent()) yield DataResult.success(new BackpackSelector(Kind.SLOT, s, slot.result().get(), null, null));
                ResourceLocation id = ResourceLocation.tryParse(s);
                yield id != null && s.indexOf(':') > 0
                    ? DataResult.success(new BackpackSelector(Kind.POWER, s, null, id, null))
                    : DataResult.error(() -> "Unknown backpack '" + s + "'. Use any, worn, carried, all, a slot such as armor.chest, a power id or an item condition.");
            }
        };
    }

    private static final Codec<BackpackSelector> STRING = Codec.STRING.comapFlatMap(BackpackSelector::parse, BackpackSelector::text);

    public static final Codec<BackpackSelector> CODEC = Codec.either(STRING, ItemCondition.CODEC).xmap(
        e -> e.map(s -> s, c -> new BackpackSelector(Kind.CONDITION, "", null, null, c)),
        b -> b.kind == Kind.CONDITION ? Either.right(b.condition) : Either.left(b));

    public boolean many() {
        return kind == Kind.ALL;
    }
}
