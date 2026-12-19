package dev.alphasucks.aea.transfer;

import net.minecraft.world.item.ItemStack;

/**
 * A set of slots aea:transfer_items can take from and put into. Stores never overwrite: putting tops up matching stacks,
 * then fills empty slots, and only as much as {@link #room} allows.
 */
public interface ItemStore {
    int size();

    /** The item in a slot. Don't change it; a backpack slot can hold more than a normal stack. */
    ItemStack get(int slot);

    boolean canTake(int slot);

    /** Removes up to {@code amount} from a slot and returns what was removed. */
    ItemStack take(int slot, int amount);

    /** How many of {@code stack} the slot can take on top of what it holds. */
    int room(int slot, ItemStack stack);

    /** Adds {@code count} of {@code stack} to the slot. Only called with at most {@link #room}. */
    void put(int slot, ItemStack stack, int count);

    /** Whether {@code stack} could replace the slot's item outright, for swapping. */
    boolean fits(int slot, ItemStack stack);

    void set(int slot, ItemStack stack);

    /** Saves changes. Called once after the transfer. */
    default void commit() {}

    /** The object the slots live in, so two stores over the same slots can be told apart. Null when unique. */
    default Object backing() {
        return null;
    }

    default int backingIndex(int slot) {
        return slot;
    }

    /** Puts as much of {@code stack} as fits and returns the rest; {@code stack} itself is left alone. */
    default ItemStack insert(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int left = stack.getCount();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < size() && left > 0; i++) {
                ItemStack in = get(i);
                if (in.isEmpty() == (pass == 0)) continue;
                int n = Math.min(left, room(i, stack));
                if (n <= 0) continue;
                if (!simulate) put(i, stack, n);
                left -= n;
            }
        }
        return left == stack.getCount() ? stack.copy() : stack.copyWithCount(left);
    }
}
