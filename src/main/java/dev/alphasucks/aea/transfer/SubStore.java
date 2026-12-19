package dev.alphasucks.aea.transfer;

import net.minecraft.world.item.ItemStack;

/** Some of another store's slots, in the given order. */
public final class SubStore implements ItemStore {
    private final ItemStore inner;
    private final int[] slots;

    public SubStore(ItemStore inner, int[] slots) {
        this.inner = inner;
        this.slots = slots;
    }

    @Override
    public int size() {
        return slots.length;
    }

    @Override
    public ItemStack get(int slot) {
        return inner.get(slots[slot]);
    }

    @Override
    public boolean canTake(int slot) {
        return inner.canTake(slots[slot]);
    }

    @Override
    public ItemStack take(int slot, int amount) {
        return inner.take(slots[slot], amount);
    }

    @Override
    public int room(int slot, ItemStack stack) {
        return inner.room(slots[slot], stack);
    }

    @Override
    public void put(int slot, ItemStack stack, int count) {
        inner.put(slots[slot], stack, count);
    }

    @Override
    public boolean fits(int slot, ItemStack stack) {
        return inner.fits(slots[slot], stack);
    }

    @Override
    public void set(int slot, ItemStack stack) {
        inner.set(slots[slot], stack);
    }

    @Override
    public void commit() {
        inner.commit();
    }

    @Override
    public Object backing() {
        return inner.backing();
    }

    @Override
    public int backingIndex(int slot) {
        return inner.backingIndex(slots[slot]);
    }
}
