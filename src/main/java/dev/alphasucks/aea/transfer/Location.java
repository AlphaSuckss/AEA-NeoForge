package dev.alphasucks.aea.transfer;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.data.ItemSlot;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Where aea:transfer_items takes items from or puts them: {@code "inventory"}, {@code "hotbar"}, {@code "equipment"},
 * {@code "ender_chest"}, {@code "drop"}, a slot such as {@code "weapon.mainhand"}, {@code {"power": id}} or
 * {@code {"backpack": ...}}, either with an optional {@code "slot"} number, or a list of these.
 */
public record Location(Kind kind, String text, @Nullable ItemSlot slot, @Nullable ResourceLocation power,
                       @Nullable BackpackSelector backpack, int index) {
    public enum Kind { INVENTORY, HOTBAR, EQUIPMENT, ENDER_CHEST, DROP, SLOT, POWER, BACKPACK }

    public static final Location INVENTORY = new Location(Kind.INVENTORY, "inventory", null, null, null, -1);

    private static DataResult<Location> parse(String s) {
        return switch (s) {
            case "inventory" -> DataResult.success(INVENTORY);
            case "hotbar" -> DataResult.success(new Location(Kind.HOTBAR, s, null, null, null, -1));
            case "equipment" -> DataResult.success(new Location(Kind.EQUIPMENT, s, null, null, null, -1));
            case "ender_chest" -> DataResult.success(new Location(Kind.ENDER_CHEST, s, null, null, null, -1));
            case "drop" -> DataResult.success(new Location(Kind.DROP, s, null, null, null, -1));
            default -> ItemSlot.parse(s).map(slot -> new Location(Kind.SLOT, s, slot, null, null, -1))
                .mapError(e -> "Unknown location '" + s + "'. Use inventory, hotbar, equipment, ender_chest, drop, a slot, {\"power\": ...} or {\"backpack\": ...}");
        };
    }

    private record Obj(Optional<ResourceLocation> power, Optional<BackpackSelector> backpack, Optional<Integer> slot) {}

    private static final Codec<Obj> OBJ = RecordCodecBuilder.create(i -> i.group(
        IdCodecs.ID.optionalFieldOf("power").forGetter(Obj::power),
        BackpackSelector.CODEC.optionalFieldOf("backpack").forGetter(Obj::backpack),
        Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("slot").forGetter(Obj::slot)
    ).apply(i, Obj::new));

    private static final Codec<Location> OBJECT = OBJ.comapFlatMap(o -> {
        if (o.power.isPresent() == o.backpack.isPresent()) return DataResult.error(() -> "A location object needs exactly one of \"power\" or \"backpack\"");
        int index = o.slot.orElse(-1);
        return o.power.isPresent()
            ? DataResult.success(new Location(Kind.POWER, "", null, o.power.get(), null, index))
            : DataResult.success(new Location(Kind.BACKPACK, "", null, null, o.backpack.get(), index));
    }, l -> new Obj(Optional.ofNullable(l.power), Optional.ofNullable(l.backpack), l.index < 0 ? Optional.empty() : Optional.of(l.index)));

    public static final Codec<Location> SINGLE = Codec.either(Codec.STRING.comapFlatMap(Location::parse, Location::text), OBJECT).xmap(
        e -> e.map(l -> l, l -> l),
        l -> l.kind == Kind.POWER || l.kind == Kind.BACKPACK ? Either.right(l) : Either.left(l));

    public static final Codec<List<Location>> CODEC = Codec.either(SINGLE, SINGLE.listOf()).xmap(
        e -> e.map(List::of, l -> l),
        l -> l.size() == 1 ? Either.left(l.get(0)) : Either.right(l));
}
