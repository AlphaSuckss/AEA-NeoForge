package dev.alphasucks.aea.backpack;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

import java.util.BitSet;

/**
 * A backpack's slots as a plain container, for the "backpack" type of aea:inventory and aea:inventory_action. Slots
 * that were changed in place are saved by {@link #commit}.
 */
final class PackContainer implements Container {
    private final InventoryHandler handler;
    private final BitSet touched = new BitSet();

    PackContainer(InventoryHandler handler) {
        this.handler = handler;
    }

    void touch(int slot) {
        touched.set(slot);
    }

    void commit() {
        for (int i = touched.nextSetBit(0); i >= 0; i = touched.nextSetBit(i + 1)) {
            handler.setStackInSlot(i, handler.getStackInSlot(i));
        }
        touched.clear();
    }

    @Override public int getContainerSize() { return handler.getSlots(); }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < handler.getSlots(); i++) if (!handler.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    @Override public ItemStack getItem(int slot) { return handler.getStackInSlot(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        touched.clear(slot);
        return handler.extractItem(slot, amount, false);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        touched.clear(slot);
        ItemStack in = handler.getStackInSlot(slot);
        return in.isEmpty() ? ItemStack.EMPTY : handler.extractItem(slot, in.getCount(), false);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        touched.clear(slot);
        handler.setStackInSlot(slot, stack);
    }

    @Override public void setChanged() {}
    @Override public boolean stillValid(Player player) { return true; }

    @Override
    public void clearContent() {
        for (int i = 0; i < handler.getSlots(); i++) handler.setStackInSlot(i, ItemStack.EMPTY);
    }
}
