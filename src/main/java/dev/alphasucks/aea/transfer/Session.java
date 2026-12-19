package dev.alphasucks.aea.transfer;

import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.ItemSlot;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiLayout;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.builtin.GuiPower;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Turns locations into stores for one transfer. A power's inventory is loaded once and shared, so taking from and
 * putting into the same power works on one copy, and it's saved once at the end.
 */
final class Session {
    private static final int[] MOB_HANDS = {98, 99};
    private static final int[] MOB_EQUIPMENT = {98, 99, 100, 101, 102, 103, 105};

    private record PowerKey(LivingEntity entity, ResourceLocation power) {}

    private final Map<PowerKey, SimpleContainer> powers = new HashMap<>();
    private final List<ItemStore> created = new ArrayList<>();

    List<ItemStore> resolve(List<Location> locations, LivingEntity entity) {
        List<ItemStore> out = new ArrayList<>(locations.size());
        for (int i = 0; i < locations.size(); i++) resolve(locations.get(i), entity, out);
        return out;
    }

    private void add(List<ItemStore> out, ItemStore store) {
        out.add(store);
        created.add(store);
    }

    private void resolve(Location l, LivingEntity entity, List<ItemStore> out) {
        Player player = entity instanceof Player p ? p : null;
        switch (l.kind()) {
            case INVENTORY -> {
                if (player != null) add(out, playerStore(player, ContainerStore.range(0, 36)));
                else if (entity instanceof InventoryCarrier carrier) {
                    SimpleContainer inv = carrier.getInventory();
                    add(out, new ContainerStore(inv, ContainerStore.range(0, inv.getContainerSize()), null, null));
                } else add(out, new SlotStore(entity, MOB_HANDS));
            }
            case HOTBAR -> add(out, player != null ? playerStore(player, ContainerStore.range(0, 9)) : new SlotStore(entity, MOB_HANDS));
            case EQUIPMENT -> add(out, player != null ? playerStore(player, new int[]{36, 37, 38, 39, 40}) : new SlotStore(entity, MOB_EQUIPMENT));
            case ENDER_CHEST -> {
                if (player != null) add(out, new ContainerStore(player.getEnderChestInventory(), ContainerStore.range(0, 27), null, null));
            }
            case DROP -> add(out, new DropStore(entity));
            case SLOT -> add(out, slotStore(l.slot(), entity, player));
            case POWER -> {
                ItemStore store = powerStore(entity, l.power());
                if (store != null) add(out, narrow(store, l.index()));
            }
            case BACKPACK -> {
                List<ItemStore> packs = Backpacks.stores(entity, l.backpack());
                for (int i = 0; i < packs.size(); i++) add(out, narrow(packs.get(i), l.index()));
            }
        }
    }

    private static ItemStore narrow(ItemStore store, int index) {
        if (index < 0) return store;
        return index < store.size() ? new SubStore(store, new int[]{index}) : new SubStore(store, new int[0]);
    }

    private static ItemStore slotStore(ItemSlot slot, LivingEntity entity, Player player) {
        if (player != null) {
            if (slot.isEnderChest()) {
                return new ContainerStore(player.getEnderChestInventory(), new int[]{slot.enderChestIndex()}, null, null);
            }
            int index = slot.index() == ItemSlot.MAINHAND ? player.getInventory().selected : slot.toContainerIndex();
            if (index >= 0 && index <= 40) return playerStore(player, new int[]{index});
        }
        return new SlotStore(entity, new int[]{slot.index()});
    }

    private static ContainerStore playerStore(Player player, int[] slots) {
        Inventory inv = player.getInventory();
        return new ContainerStore(inv, slots, new PlayerRules(player), null);
    }

    /** Armor slots of a player only take what can be worn there, hold one item, and keep cursed armor on. */
    private record PlayerRules(Player player) implements ContainerStore.Rules {
        private static EquipmentSlot armor(int index) {
            return switch (index) {
                case 36 -> EquipmentSlot.FEET;
                case 37 -> EquipmentSlot.LEGS;
                case 38 -> EquipmentSlot.CHEST;
                case 39 -> EquipmentSlot.HEAD;
                default -> null;
            };
        }

        @Override
        public boolean accepts(int index, ItemStack stack) {
            EquipmentSlot slot = armor(index);
            return slot == null || player.getEquipmentSlotForItem(stack) == slot;
        }

        @Override
        public boolean canTake(int index, ItemStack stack) {
            return armor(index) == null || player.isCreative()
                || !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
        }

        @Override
        public int limit(int index, ItemStack stack) {
            return armor(index) == null ? Integer.MAX_VALUE : 1;
        }
    }

    private ItemStore powerStore(LivingEntity entity, ResourceLocation ref) {
        // A GUI power can be named by its power id or its "id"; both are the same slots.
        ResourceLocation gui = GuiPower.resolve(PowerContainer.of(entity), ref);
        ResourceLocation power = gui != null ? gui : ref;
        PowerKey key = new PowerKey(entity, power);
        SimpleContainer container = powers.get(key);
        if (container == null) {
            if (!holds(entity, power)) return null;
            container = InventoryPower.openContainer(entity, power);
            if (container == null) return null;
            powers.put(key, container);
        }
        ContainerStore.Rules rules = guiRules(entity, power);
        return new ContainerStore(container, ContainerStore.range(0, container.getContainerSize()), rules, () -> {});
    }

    /**
     * Only powers the entity has, and not a closed GUI without "memory": its slots are thrown away, so items moved there
     * would be lost.
     */
    private static boolean holds(LivingEntity entity, ResourceLocation power) {
        PowerContainer powers = PowerContainer.of(entity);
        if (powers == null || !powers.hasPower(power)) return false;
        GuiPower.Config cfg = GuiPower.configOf(power);
        return cfg == null || cfg.memory() || GuiPower.openMenu(entity, GuiPower.storageKey(power, cfg)) != null;
    }

    /** A GUI power's slots keep their rules: only input slots take items, with their item condition and stack size. */
    private static ContainerStore.Rules guiRules(LivingEntity entity, ResourceLocation ref) {
        ResourceLocation powerId = GuiPower.resolve(PowerContainer.of(entity), ref);
        if (powerId == null) return null;
        GuiPower.Config cfg = GuiPower.configOf(powerId);
        if (cfg == null) return null;
        GuiLayout layout = cfg.layout();
        return new ContainerStore.Rules() {
            @Override
            public boolean accepts(int index, ItemStack stack) {
                if (index >= layout.slotCount()) return false;
                GuiElement.SlotRules rules = layout.slot(index).rules();
                if (rules.mode() != GuiElement.SlotMode.INPUT) return false;
                Optional<ItemCondition> condition = rules.itemCondition();
                return condition.isEmpty() || condition.get().test(new ItemCtx(stack, entity.level(), entity));
            }

            @Override
            public boolean canTake(int index, ItemStack stack) {
                return index < layout.slotCount() && !layout.slot(index).display();
            }

            @Override
            public int limit(int index, ItemStack stack) {
                return index < layout.slotCount() ? layout.slot(index).rules().maxStack().orElse(Integer.MAX_VALUE) : 0;
            }
        };
    }

    void commit() {
        for (Map.Entry<PowerKey, SimpleContainer> e : powers.entrySet()) {
            InventoryPower.saveContainer(e.getKey().entity(), e.getKey().power(), e.getValue());
        }
        for (int i = 0; i < created.size(); i++) created.get(i).commit();
    }
}
