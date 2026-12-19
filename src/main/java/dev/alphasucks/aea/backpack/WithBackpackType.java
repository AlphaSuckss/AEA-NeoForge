package dev.alphasucks.aea.backpack;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import dev.alphasucks.aea.transfer.BackpackSelector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Reads one of Apoli's inventory types with "backpack" allowed in its inventory type field, plus a "backpack" field
 * saying which backpacks. Apoli's own codec reads the rest, with that field hidden from it.
 */
final class WithBackpackType<C> extends MapCodec<WithBackpackType.Parsed<C>> {
    record Parsed<C>(C base, List<String> types, BackpackSelector backpack) {
        boolean has(String type) {
            return types.contains(type);
        }
    }

    private static final Set<String> TYPES = Set.of("inventory", "power", "backpack");
    private static final Codec<List<String>> TYPE_LIST = Codec.either(Codec.STRING, Codec.STRING.listOf()).xmap(
        e -> e.map(List::of, l -> l), l -> l.size() == 1 ? Either.left(l.get(0)) : Either.right(l));

    private final MapCodec<C> base;
    private final String field;
    private final boolean list;
    private final BackpackSelector fallback;

    WithBackpackType(MapCodec<C> base, String field, boolean list, BackpackSelector fallback) {
        this.base = base;
        this.field = field;
        this.list = list;
        this.fallback = fallback;
    }

    @Override
    public <T> Stream<T> keys(DynamicOps<T> ops) {
        return Stream.concat(base.keys(ops), Stream.of(ops.createString("backpack")));
    }

    @Override
    public <T> DataResult<Parsed<C>> decode(DynamicOps<T> ops, MapLike<T> input) {
        T raw = input.get(field);
        List<String> types = List.of("inventory");
        if (raw != null) {
            DataResult<List<String>> parsed = list ? TYPE_LIST.parse(ops, raw) : Codec.STRING.parse(ops, raw).map(List::of);
            if (parsed.error().isPresent()) return DataResult.error(() -> "\"" + field + "\": " + parsed.error().get().message());
            types = parsed.result().orElse(types);
            for (String type : types) {
                if (!TYPES.contains(type)) return DataResult.error(() -> "Unknown inventory type '" + type + "'. Use inventory, power or backpack.");
            }
        }
        BackpackSelector backpack = fallback;
        T rawPack = input.get("backpack");
        if (rawPack != null) {
            DataResult<BackpackSelector> parsed = BackpackSelector.CODEC.parse(ops, rawPack);
            if (parsed.error().isPresent()) return DataResult.error(() -> "\"backpack\": " + parsed.error().get().message());
            backpack = parsed.result().orElse(fallback);
        }
        List<String> finalTypes = types;
        BackpackSelector finalPack = backpack;
        return base.decode(ops, without(ops, input)).map(c -> new Parsed<>(c, finalTypes, finalPack));
    }

    private <T> MapLike<T> without(DynamicOps<T> ops, MapLike<T> input) {
        return new MapLike<>() {
            private boolean hidden(T key) {
                return ops.getStringValue(key).result().map(s -> s.equals(field) || s.equals("backpack")).orElse(false);
            }

            @Override
            public @Nullable T get(T key) {
                return hidden(key) ? null : input.get(key);
            }

            @Override
            public @Nullable T get(String key) {
                return key.equals(field) || key.equals("backpack") ? null : input.get(key);
            }

            @Override
            public Stream<Pair<T, T>> entries() {
                return input.entries().filter(p -> !hidden(p.getFirst()));
            }
        };
    }

    @Override
    public <T> RecordBuilder<T> encode(Parsed<C> input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        RecordBuilder<T> out = base.encode(input.base, ops, prefix);
        List<String> types = new ArrayList<>(input.types);
        out.add(field, list ? TYPE_LIST.encodeStart(ops, types) : Codec.STRING.encodeStart(ops, types.get(0)));
        out.add("backpack", BackpackSelector.CODEC.encodeStart(ops, input.backpack));
        return out;
    }
}
