package dev.alphasucks.aea.transfer;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** {@code "drop"}: drops what's put in at the entity's feet. Nothing can be taken from it. */
public final class DropStore implements ItemStore {
    private final LivingEntity entity;

    public DropStore(LivingEntity entity) {
        this.entity = entity;
    }

    public static void drop(LivingEntity entity, ItemStack stack) {
        while (!stack.isEmpty()) {
            ItemStack part = stack.split(Math.max(1, stack.getMaxStackSize()));
            if (entity instanceof Player player) player.drop(part, false, true);
            else entity.spawnAtLocation(part);
        }
    }

    @Override
    public int size() {
        return 0;
    }

    @Override
    public ItemStack get(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTake(int slot) {
        return false;
    }

    @Override
    public ItemStack take(int slot, int amount) {
        return ItemStack.EMPTY;
    }

    @Override
    public int room(int slot, ItemStack stack) {
        return 0;
    }

    @Override
    public void put(int slot, ItemStack stack, int count) {}

    @Override
    public boolean fits(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public void set(int slot, ItemStack stack) {}

    @Override
    public ItemStack insert(ItemStack stack, boolean simulate) {
        if (!simulate) drop(entity, stack.copy());
        return ItemStack.EMPTY;
    }
}
