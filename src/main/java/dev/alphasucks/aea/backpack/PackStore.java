package dev.alphasucks.aea.backpack;

import dev.alphasucks.aea.transfer.ItemStore;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

import java.util.UUID;

/**
 * A backpack's slots for aea:transfer_items. Putting items in goes through the backpack's own insert, so its filters
 * and upgrades (void, compacting and so on) apply. A backpack never goes into itself.
 */
final class PackStore implements ItemStore {
    private final InventoryHandler handler;
    private final UUID self;

    PackStore(IBackpackWrapper wrapper) {
        this.handler = wrapper.getInventoryHandler();
        this.self = wrapper.getContentsUuid().orElse(null);
    }

    private boolean isSelf(ItemStack stack) {
        return self != null && self.equals(Packs.contentsId(stack));
    }

    @Override public int size() { return handler.getSlots(); }
    @Override public ItemStack get(int slot) { return handler.getStackInSlot(slot); }
    @Override public boolean canTake(int slot) { return handler.isSlotAccessible(slot); }
    @Override public ItemStack take(int slot, int amount) { return handler.extractItem(slot, amount, false); }

    @Override
    public int room(int slot, ItemStack stack) {
        if (stack.isEmpty() || isSelf(stack)) return 0;
        int cap = handler.getStackLimit(slot, stack);
        if (cap <= 0) return 0;
        return cap - handler.insertItemOnlyToSlot(slot, stack.copyWithCount(cap), true).getCount();
    }

    @Override
    public void put(int slot, ItemStack stack, int count) {
        handler.insertItemOnlyToSlot(slot, stack.copyWithCount(count), false);
    }

    @Override
    public boolean fits(int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        return !isSelf(stack) && handler.isItemValid(slot, stack) && stack.getCount() <= handler.getStackLimit(slot, stack);
    }

    @Override public void set(int slot, ItemStack stack) { handler.setStackInSlot(slot, stack); }
    @Override public Object backing() { return handler; }

    @Override
    public ItemStack insert(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (isSelf(stack)) return stack.copy();
        return handler.insertItem(stack.copy(), simulate);
    }
}
