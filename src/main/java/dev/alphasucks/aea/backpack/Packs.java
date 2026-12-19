package dev.alphasucks.aea.backpack;

import dev.alphasucks.aea.transfer.BackpackSelector;
import dev.overgrown.apoli.condition.context.ItemCtx;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import org.jetbrains.annotations.Nullable;

/**
 * Finds an entity's backpacks. Players' come from the mod's own list (inventory, offhand, chest, Curios and
 * aea:backpack powers); other mobs only have the one on their chest.
 */
public final class Packs {
    private Packs() {}

    /** A backpack and where it is, in the mod's terms, so it can be opened. */
    public record Found(ItemStack stack, String handler, String identifier, int slot, boolean worn) {}

    public static List<Found> all(LivingEntity entity) {
        List<Found> out = new ArrayList<>(2);
        if (entity instanceof Player player) {
            PlayerInventoryProvider.get().runOnBackpacks(player, (stack, handler, identifier, slot) -> {
                out.add(new Found(stack, handler, identifier, slot, worn(handler)));
                return false;
            });
        } else {
            ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
            if (chest.getItem() instanceof BackpackItem) {
                out.add(new Found(chest, PlayerInventoryProvider.ARMOR_INVENTORY, "", 0, true));
            }
        }
        return out;
    }

    private static boolean worn(String handler) {
        return !PlayerInventoryProvider.MAIN_INVENTORY.equals(handler) && !PlayerInventoryProvider.OFFHAND_INVENTORY.equals(handler);
    }

    public static List<Found> select(LivingEntity entity, BackpackSelector selector) {
        List<Found> all = all(entity);
        if (all.isEmpty()) return all;
        switch (selector.kind()) {
            case ALL -> {
                return all;
            }
            case ANY -> {
                for (Found f : all) if (f.worn && !BackpackPower.isPowerHandler(f.handler)) return List.of(f);
                for (Found f : all) if (f.worn) return List.of(f);
                return List.of(all.get(0));
            }
            case WORN, CARRIED -> {
                boolean worn = selector.kind() == BackpackSelector.Kind.WORN;
                for (Found f : all) if (f.worn == worn) return List.of(f);
                return List.of();
            }
            case SLOT -> {
                SlotAccess access = entity.getSlot(selector.slot().index());
                ItemStack stack = access == SlotAccess.NULL ? ItemStack.EMPTY : access.get();
                if (stack.isEmpty()) return List.of();
                for (Found f : all) if (f.stack == stack) return List.of(f);
                return List.of();
            }
            case POWER -> {
                String id = selector.power().toString();
                for (Found f : all) if (BackpackPower.isPowerHandler(f.handler) && f.identifier.equals(id)) return List.of(f);
                return List.of();
            }
            case CONDITION -> {
                for (Found f : all) {
                    if (selector.condition().test(new ItemCtx(f.stack, entity.level(), entity))) return List.of(f);
                }
                return List.of();
            }
        }
        return List.of();
    }

    /** The backpack's contents, without making new storage for a backpack that has never been opened. */
    public static Optional<IBackpackWrapper> existing(ItemStack stack) {
        if (!(stack.getItem() instanceof BackpackItem) || !stack.has(ModCoreDataComponents.STORAGE_UUID)) return Optional.empty();
        return Optional.of(wrapper(stack));
    }

    /** The id the backpack's contents are saved under, or null when it has none yet. */
    public static @Nullable UUID contentsId(ItemStack stack) {
        return stack.getItem() instanceof BackpackItem ? stack.get(ModCoreDataComponents.STORAGE_UUID) : null;
    }

    public static IBackpackWrapper wrapper(ItemStack stack) {
        try {
            return BackpackWrapper.fromStack(stack);
        } catch (IllegalStateException e) {
            // A linked backpack whose storage is gone: treat it as having no slots.
            return IBackpackWrapper.Noop.INSTANCE;
        }
    }

    /** How full a backpack is, from 0 to 1: each slot counts as full when it holds as many as it can. */
    public static double fill(ItemStack stack) {
        return existing(stack).map(w -> fill(w.getInventoryHandler())).orElse(0.0);
    }

    private static double fill(InventoryHandler handler) {
        int slots = handler.getSlots();
        if (slots == 0) return 0;
        double sum = 0;
        for (int i = 0; i < slots; i++) {
            ItemStack in = handler.getStackInSlot(i);
            if (in.isEmpty()) continue;
            int limit = handler.getStackLimit(i, in);
            sum += limit <= 0 ? 1 : Math.min(1, in.getCount() / (double) limit);
        }
        return sum / slots;
    }
}
