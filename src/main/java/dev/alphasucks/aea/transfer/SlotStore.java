package dev.alphasucks.aea.transfer;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Slots of an entity by their vanilla slot number ({@code weapon.mainhand} is 98, {@code armor.chest} 102, and so on),
 * for mobs, horses and villagers. Armor slots only take what can be worn there, and cursed armor stays on.
 */
public final class SlotStore implements ItemStore {
    private final LivingEntity entity;
    private final int[] ids;
    private final SlotAccess[] access;

    public SlotStore(LivingEntity entity, int[] ids) {
        this.entity = entity;
        this.ids = ids;
        this.access = new SlotAccess[ids.length];
        for (int i = 0; i < ids.length; i++) access[i] = entity.getSlot(ids[i]);
    }

    private static EquipmentSlot armorSlot(int id) {
        return switch (id) {
            case 100 -> EquipmentSlot.FEET;
            case 101 -> EquipmentSlot.LEGS;
            case 102 -> EquipmentSlot.CHEST;
            case 103 -> EquipmentSlot.HEAD;
            case 105 -> EquipmentSlot.BODY;
            default -> null;
        };
    }

    @Override
    public int size() {
        return ids.length;
    }

    @Override
    public ItemStack get(int slot) {
        return access[slot] == SlotAccess.NULL ? ItemStack.EMPTY : access[slot].get();
    }

    @Override
    public boolean canTake(int slot) {
        ItemStack in = get(slot);
        if (in.isEmpty()) return false;
        if (armorSlot(ids[slot]) == null) return true;
        return entity instanceof Player p && p.isCreative()
            || !EnchantmentHelper.has(in, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    @Override
    public ItemStack take(int slot, int amount) {
        ItemStack in = get(slot).copy();
        if (in.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack out = in.split(Math.min(amount, in.getCount()));
        access[slot].set(in.isEmpty() ? ItemStack.EMPTY : in);
        return out;
    }

    private boolean accepts(int slot, ItemStack stack) {
        if (access[slot] == SlotAccess.NULL) return false;
        EquipmentSlot armor = armorSlot(ids[slot]);
        return armor == null || entity.getEquipmentSlotForItem(stack) == armor;
    }

    @Override
    public int room(int slot, ItemStack stack) {
        if (stack.isEmpty() || !accepts(slot, stack)) return 0;
        ItemStack in = get(slot);
        int max = single(ids[slot]) ? 1 : stack.getMaxStackSize();
        if (in.isEmpty()) return probe(slot, stack) ? max : 0;
        if (!ItemStack.isSameItemSameComponents(in, stack)) return 0;
        return Math.max(0, Math.min(max, in.getMaxStackSize()) - in.getCount());
    }

    /** Armor, a saddle and a donkey's chest. The slots from 500 on are a donkey's inventory, which holds full stacks. */
    private boolean single(int id) {
        return armorSlot(id) != null || id >= 400 && id < 499 || id == 499 && !(entity instanceof Player);
    }

    /** Whether the slot takes this item at all; some slots, such as a horse's saddle slot, refuse wrong items. */
    private boolean probe(int slot, ItemStack stack) {
        if (ids[slot] < 400) return true;
        ItemStack before = access[slot].get();
        if (!access[slot].set(stack.copyWithCount(1))) return false;
        access[slot].set(before);
        return true;
    }

    @Override
    public void put(int slot, ItemStack stack, int count) {
        ItemStack in = get(slot);
        ItemStack next = in.isEmpty() ? stack.copyWithCount(count) : in.copyWithCount(in.getCount() + count);
        if (!access[slot].set(next)) DropStore.drop(entity, stack.copyWithCount(count));
    }

    @Override
    public boolean fits(int slot, ItemStack stack) {
        return stack.isEmpty() || accepts(slot, stack) && stack.getCount() <= (single(ids[slot]) ? 1 : stack.getMaxStackSize()) && probe(slot, stack);
    }

    @Override
    public void set(int slot, ItemStack stack) {
        if (!access[slot].set(stack) && !stack.isEmpty()) DropStore.drop(entity, stack);
    }

    @Override
    public Object backing() {
        return entity;
    }

    @Override
    public int backingIndex(int slot) {
        return ids[slot];
    }
}
