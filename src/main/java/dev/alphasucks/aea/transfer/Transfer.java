package dev.alphasucks.aea.transfer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Expression;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The shared part of aea:transfer_items: what to move, from where, to where, and how much. */
public final class Transfer {
    private Transfer() {}

    public enum Order implements StringRepresentable {
        FIRST("first"), LAST("last"), RANDOM("random");
        public static final Codec<Order> CODEC = StringRepresentable.fromEnum(Order::values);
        private final String name;

        Order(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public enum Overflow implements StringRepresentable {
        KEEP("keep"), DROP("drop");
        public static final Codec<Overflow> CODEC = StringRepresentable.fromEnum(Overflow::values);
        private final String name;

        Overflow(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Spec(List<Location> from, List<Location> to, Optional<ItemCondition> itemCondition,
                       Optional<Expression> amount, Optional<Expression> stacks, Order order, boolean swap,
                       Overflow overflow, Optional<ItemAction> itemAction) {
        public static final MapCodec<Spec> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Location.CODEC.optionalFieldOf("from", List.of(Location.INVENTORY)).forGetter(Spec::from),
            Location.CODEC.optionalFieldOf("to", List.of(Location.INVENTORY)).forGetter(Spec::to),
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Spec::itemCondition),
            Expression.INT_OR_EXPR.optionalFieldOf("amount").forGetter(Spec::amount),
            Expression.INT_OR_EXPR.optionalFieldOf("stacks").forGetter(Spec::stacks),
            Order.CODEC.optionalFieldOf("order", Order.FIRST).forGetter(Spec::order),
            Codec.BOOL.optionalFieldOf("swap", false).forGetter(Spec::swap),
            Overflow.CODEC.optionalFieldOf("overflow", Overflow.KEEP).forGetter(Spec::overflow),
            LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(Spec::itemAction)
        ).apply(i, Spec::new));
    }

    private record Entry(ItemStore store, int slot) {}

    /**
     * Moves items from {@code from}'s locations to {@code to}'s and returns how many left their slots. {@code holder}
     * evaluates the amounts and the item condition.
     */
    public static int run(Spec spec, LivingEntity from, LivingEntity to, LivingEntity holder) {
        if (from.level().isClientSide()) return 0;
        Session session = new Session();
        List<ItemStore> sources = session.resolve(spec.from, from);
        List<ItemStore> targets = session.resolve(spec.to, to);
        try {
            if (spec.swap && sizeOf(sources) == 1 && sizeOf(targets) == 1) return swap(spec, sources, targets, to, holder);
            targets = separate(sources, targets);
            return move(spec, sources, targets, from, to, holder);
        } finally {
            session.commit();
        }
    }

    private static int sizeOf(List<ItemStore> stores) {
        int n = 0;
        for (int i = 0; i < stores.size(); i++) n += stores.get(i).size();
        return n;
    }

    private static ItemStore single(List<ItemStore> stores) {
        for (int i = 0; i < stores.size(); i++) if (stores.get(i).size() == 1) return stores.get(i);
        return null;
    }

    private static boolean matches(Spec spec, ItemStack stack, LivingEntity holder) {
        return spec.itemCondition.isEmpty() || spec.itemCondition.get().test(new ItemCtx(stack, holder.level(), holder));
    }

    private static ItemStack act(Spec spec, ItemStack stack, LivingEntity receiver) {
        if (spec.itemAction.isEmpty()) return stack;
        ItemStack[] out = {stack};
        spec.itemAction.get().run(new ItemCtx(stack, receiver.level(), receiver, s -> out[0] = s));
        return out[0];
    }

    private static int swap(Spec spec, List<ItemStore> sources, List<ItemStore> targets, LivingEntity to, LivingEntity holder) {
        ItemStore a = single(sources);
        ItemStore b = single(targets);
        if (a.backing() != null && a.backing() == b.backing() && a.backingIndex(0) == b.backingIndex(0)) return 0;
        ItemStack x = a.get(0);
        ItemStack y = b.get(0);
        if (x.isEmpty() && y.isEmpty()) return 0;
        if (!x.isEmpty() && (!a.canTake(0) || !matches(spec, x, holder))) return 0;
        if (!y.isEmpty() && !b.canTake(0)) return 0;
        ItemStack moving = x.isEmpty() ? ItemStack.EMPTY : act(spec, x.copy(), to);
        ItemStack back = y.copy();
        if (!b.fits(0, moving) || !a.fits(0, back)) return 0;
        a.set(0, back);
        b.set(0, moving);
        return Math.max(x.getCount(), y.getCount());
    }

    /**
     * When both sides share slots, such as inventory and hotbar, the shared slots are left out of the bigger side, so
     * "inventory" to "hotbar" takes from the rest of the inventory, and "hotbar" to "inventory" fills the rest of it.
     */
    private static List<ItemStore> separate(List<ItemStore> sources, List<ItemStore> targets) {
        List<ItemStore> out = null;
        for (int s = 0; s < sources.size(); s++) {
            ItemStore src = sources.get(s);
            if (src.backing() == null) continue;
            for (int t = 0; t < targets.size(); t++) {
                ItemStore dst = out == null ? targets.get(t) : out.get(t);
                if (dst.backing() != src.backing()) continue;
                IntSet srcIdx = indices(src);
                IntSet overlap = new IntOpenHashSet();
                for (int i = 0; i < dst.size(); i++) if (srcIdx.contains(dst.backingIndex(i))) overlap.add(dst.backingIndex(i));
                if (overlap.isEmpty()) continue;
                if (out == null) out = new ArrayList<>(targets);
                if (src.size() >= dst.size()) sources.set(s, src = without(src, overlap));
                else out.set(t, without(dst, overlap));
            }
        }
        return out == null ? targets : out;
    }

    private static IntSet indices(ItemStore store) {
        IntSet set = new IntOpenHashSet(store.size());
        for (int i = 0; i < store.size(); i++) set.add(store.backingIndex(i));
        return set;
    }

    private static ItemStore without(ItemStore store, IntSet drop) {
        int[] keep = new int[store.size()];
        int n = 0;
        for (int i = 0; i < store.size(); i++) if (!drop.contains(store.backingIndex(i))) keep[n++] = i;
        return new SubStore(store, java.util.Arrays.copyOf(keep, n));
    }

    private static int limit(Optional<Expression> expr, LivingEntity holder) {
        if (expr.isEmpty()) return Integer.MAX_VALUE;
        return Math.max(0, expr.get().evalInt(holder));
    }

    private static ItemStack insert(List<ItemStore> targets, ItemStack stack, boolean simulate) {
        ItemStack rest = stack;
        for (int i = 0; i < targets.size() && !rest.isEmpty(); i++) rest = targets.get(i).insert(rest, simulate);
        return rest;
    }

    private static int move(Spec spec, List<ItemStore> sources, List<ItemStore> targets, LivingEntity from,
                            LivingEntity to, LivingEntity holder) {
        int amountLeft = limit(spec.amount, holder);
        int stacksLeft = limit(spec.stacks, holder);
        List<Entry> entries = new ArrayList<>();
        for (int s = 0; s < sources.size(); s++) {
            ItemStore store = sources.get(s);
            for (int i = 0; i < store.size(); i++) entries.add(new Entry(store, i));
        }
        if (spec.order == Order.LAST) java.util.Collections.reverse(entries);
        else if (spec.order == Order.RANDOM) net.minecraft.Util.shuffle(entries, holder.getRandom());
        boolean dropRest = spec.overflow == Overflow.DROP;
        int moved = 0;
        for (int e = 0; e < entries.size() && amountLeft > 0 && stacksLeft > 0; e++) {
            Entry entry = entries.get(e);
            ItemStore store = entry.store;
            int slot = entry.slot;
            if (!store.canTake(slot)) continue;
            ItemStack in = store.get(slot);
            if (in.isEmpty() || !matches(spec, in, holder)) continue;
            int want = Math.min(in.getCount(), amountLeft);
            int n = dropRest ? want : want - insert(targets, in.copyWithCount(want), true).getCount();
            if (n <= 0) continue;
            ItemStack taken = store.take(slot, n);
            if (taken.isEmpty()) continue;
            int count = taken.getCount();
            ItemStack rest = insert(targets, act(spec, taken, to), false);
            if (!rest.isEmpty()) {
                if (dropRest) DropStore.drop(to, rest);
                else {
                    // Targets that share slots can promise the same room twice; what went back wasn't moved.
                    count = Math.max(0, count - rest.getCount());
                    rest = store.insert(rest, false);
                    if (!rest.isEmpty()) DropStore.drop(from, rest);
                    if (count == 0) continue;
                }
            }
            moved += count;
            amountLeft -= count;
            stacksLeft--;
        }
        return moved;
    }
}
