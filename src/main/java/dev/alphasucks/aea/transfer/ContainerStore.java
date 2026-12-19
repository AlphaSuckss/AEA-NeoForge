package dev.alphasucks.aea.transfer;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Some slots of a vanilla container: the player's inventory, an ender chest, or a power's inventory. */
public final class ContainerStore implements ItemStore {
    /** Extra rules for a slot, such as a GUI slot's item condition or an armor slot's item type. */
    public interface Rules {
        boolean accepts(int index, ItemStack stack);

        boolean canTake(int index, ItemStack stack);

        int limit(int index, ItemStack stack);
    }

    private final Container container;
    private int[] slots;
    private final @Nullable Rules rules;
    private final @Nullable Runnable commit;

    public ContainerStore(Container container, int[] slots, @Nullable Rules rules, @Nullable Runnable commit) {
        this.container = container;
        this.slots = slots;
        this.rules = rules;
        this.commit = commit;
    }

    public static int[] range(int from, int toExclusive) {
        int[] out = new int[Math.max(0, toExclusive - from)];
        for (int i = 0; i < out.length; i++) out[i] = from + i;
        return out;
    }

    int[] slots() {
        return slots;
    }

    void slots(int[] slots) {
        this.slots = slots;
    }

    @Override
    public int size() {
        return slots.length;
    }

    @Override
    public ItemStack get(int slot) {
        return container.getItem(slots[slot]);
    }

    @Override
    public boolean canTake(int slot) {
        ItemStack in = get(slot);
        return !in.isEmpty() && (rules == null || rules.canTake(slots[slot], in));
    }

    @Override
    public ItemStack take(int slot, int amount) {
        ItemStack in = get(slot);
        if (in.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack out = in.split(Math.min(amount, in.getCount()));
        container.setItem(slots[slot], in.isEmpty() ? ItemStack.EMPTY : in);
        return out;
    }

    private int limit(int index, ItemStack stack) {
        int limit = Math.min(container.getMaxStackSize(), stack.getMaxStackSize());
        return rules == null ? limit : Math.min(limit, rules.limit(index, stack));
    }

    private boolean accepts(int index, ItemStack stack) {
        return container.canPlaceItem(index, stack) && (rules == null || rules.accepts(index, stack));
    }

    @Override
    public int room(int slot, ItemStack stack) {
        int index = slots[slot];
        if (stack.isEmpty() || !accepts(index, stack)) return 0;
        ItemStack in = container.getItem(index);
        if (in.isEmpty()) return limit(index, stack);
        if (!ItemStack.isSameItemSameComponents(in, stack)) return 0;
        return Math.max(0, limit(index, stack) - in.getCount());
    }

    @Override
    public void put(int slot, ItemStack stack, int count) {
        int index = slots[slot];
        ItemStack in = container.getItem(index);
        if (in.isEmpty()) container.setItem(index, stack.copyWithCount(count));
        else {
            in.grow(count);
            container.setItem(index, in);
        }
    }

    @Override
    public boolean fits(int slot, ItemStack stack) {
        int index = slots[slot];
        return stack.isEmpty() || accepts(index, stack) && stack.getCount() <= limit(index, stack);
    }

    @Override
    public void set(int slot, ItemStack stack) {
        container.setItem(slots[slot], stack);
    }

    @Override
    public void commit() {
        if (commit != null) commit.run();
        else container.setChanged();
    }

    @Override
    public Object backing() {
        return container;
    }

    @Override
    public int backingIndex(int slot) {
        return slots[slot];
    }
}
