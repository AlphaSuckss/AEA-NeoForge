package dev.alphasucks.aea.backpack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import dev.overgrown.apoli.data.IdOrTag;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeWrapper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** aea:action_on_backpack, aea:prevent_backpack and aea:modify_backpack_upgrade. */
public final class BackpackPowers {
    private BackpackPowers() {}

    public static final ResourceLocation ACTION_ON = ResourceLocation.fromNamespaceAndPath("aea", "action_on_backpack");
    public static final ResourceLocation PREVENT = ResourceLocation.fromNamespaceAndPath("aea", "prevent_backpack");
    public static final ResourceLocation MODIFY_UPGRADE = ResourceLocation.fromNamespaceAndPath("aea", "modify_backpack_upgrade");

    /** Runs "open_action" and "close_action" on the holder, and "item_action" on the backpack when it opens. */
    public record ActionOn(Optional<ItemCondition> itemCondition, Optional<EntityAction> openAction,
                           Optional<EntityAction> closeAction, Optional<ItemAction> itemAction) {}

    public static final class ActionOnPower extends PowerType<ActionOn> {
        @Override
        public MapCodec<ActionOn> configCodec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(ActionOn::itemCondition),
                LoggedOptionalField.of("open_action", EntityAction.CODEC).forGetter(ActionOn::openAction),
                LoggedOptionalField.of("close_action", EntityAction.CODEC).forGetter(ActionOn::closeAction),
                LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(ActionOn::itemAction)
            ).apply(i, ActionOn::new));
        }
    }

    /** Stops the holder opening ("open") and wearing ("wear") backpacks that pass "item_condition", with a "message". */
    public record Prevent(Optional<ItemCondition> itemCondition, boolean open, boolean wear, Optional<Component> message) {}

    public static final class PreventPower extends PowerType<Prevent> {
        @Override
        public MapCodec<Prevent> configCodec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Prevent::itemCondition),
                Codec.BOOL.optionalFieldOf("open", true).forGetter(Prevent::open),
                Codec.BOOL.optionalFieldOf("wear", true).forGetter(Prevent::wear),
                LoggedOptionalField.of("message", TextComponent.CODEC).forGetter(Prevent::message)
            ).apply(i, Prevent::new));
        }
    }

    /**
     * Changes the holder's backpack upgrades that match "upgrade" (all when left out): "disabled" stops the ones that
     * run every tick, and "radius_modifier" changes the magnet upgrade's reach.
     */
    public record ModifyUpgrade(Optional<IdOrTag<Item>> upgrade, boolean disabled, List<AttributeModifier> radiusModifier) {
        boolean matches(ItemStack upgradeStack) {
            return upgrade.isEmpty() || upgrade.get().matches(upgradeStack.getItemHolder());
        }
    }

    public static final class ModifyUpgradePower extends PowerType<ModifyUpgrade> {
        @Override
        public MapCodec<ModifyUpgrade> configCodec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                IdOrTag.codec(Registries.ITEM).optionalFieldOf("upgrade").forGetter(ModifyUpgrade::upgrade),
                Codec.BOOL.optionalFieldOf("disabled", false).forGetter(ModifyUpgrade::disabled),
                AttributeModifier.LIST_OR_SINGLE.optionalFieldOf("radius_modifier", List.of()).forGetter(ModifyUpgrade::radiusModifier)
            ).apply(i, ModifyUpgrade::new));
        }
    }

    private static final java.util.Map<Object, Boolean> PREVENTED = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    static void registerEvents() {
        NeoForge.EVENT_BUS.addListener(PlayerContainerEvent.Open.class, BackpackPowers::onOpen);
        NeoForge.EVENT_BUS.addListener(PlayerContainerEvent.Close.class, BackpackPowers::onClose);
        NeoForge.EVENT_BUS.addListener(LivingEquipmentChangeEvent.class, BackpackPowers::onEquip);
    }

    private static @Nullable ItemStack backpackOf(Player player, Object menu) {
        if (!(menu instanceof BackpackContainer container)) return null;
        try {
            return container.getBackpackContext().getBackpackWrapper(player).getBackpack();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean passes(Optional<ItemCondition> condition, ItemStack stack, LivingEntity holder) {
        return condition.isEmpty() || condition.get().test(new ItemCtx(stack, holder.level(), holder));
    }

    private static void onOpen(PlayerContainerEvent.Open event) {
        Player player = event.getEntity();
        boolean prevents = PowerLookup.holdsType(player, PREVENT);
        boolean acts = PowerLookup.holdsType(player, ACTION_ON);
        if (!prevents && !acts) return;
        ItemStack backpack = backpackOf(player, event.getContainer());
        if (backpack == null) return;
        if (prevents) {
            Prevent hit = firstPrevent(player, backpack, true);
            if (hit != null) {
                PREVENTED.put(event.getContainer(), Boolean.TRUE);
                player.closeContainer();
                hit.message.ifPresent(m -> player.displayClientMessage(m, true));
                return;
            }
        }
        if (acts) {
            for (ActionOn cfg : PowerLookup.active(player, ACTION_ON, ActionOn.class)) {
                if (!passes(cfg.itemCondition, backpack, player)) continue;
                cfg.itemAction.ifPresent(a -> a.run(new ItemCtx(backpack, player.level(), player)));
                cfg.openAction.ifPresent(a -> a.run(EntityCtx.of(player, player.level())));
            }
        }
    }

    private static void onClose(PlayerContainerEvent.Close event) {
        Player player = event.getEntity();
        if (!PREVENTED.isEmpty() && PREVENTED.remove(event.getContainer()) != null) return;
        if (!PowerLookup.holdsType(player, ACTION_ON)) return;
        ItemStack backpack = backpackOf(player, event.getContainer());
        if (backpack == null) return;
        for (ActionOn cfg : PowerLookup.active(player, ACTION_ON, ActionOn.class)) {
            if (passes(cfg.itemCondition, backpack, player)) cfg.closeAction.ifPresent(a -> a.run(EntityCtx.of(player, player.level())));
        }
    }

    private static @Nullable Prevent firstPrevent(LivingEntity entity, ItemStack backpack, boolean open) {
        for (Prevent cfg : PowerLookup.active(entity, PREVENT, Prevent.class)) {
            if ((open ? cfg.open : cfg.wear) && passes(cfg.itemCondition, backpack, entity)) return cfg;
        }
        return null;
    }

    private static void onEquip(LivingEquipmentChangeEvent event) {
        if (event.getSlot() != EquipmentSlot.CHEST) return;
        ItemStack to = event.getTo();
        if (!(to.getItem() instanceof BackpackItem)) return;
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !PowerLookup.holdsType(entity, PREVENT)) return;
        Prevent hit = firstPrevent(entity, to, false);
        if (hit == null) return;
        ItemStack worn = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (worn != to && !ItemStack.matches(worn, to)) return;
        entity.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        if (entity instanceof Player player) {
            if (!player.getInventory().add(worn)) player.drop(worn, false);
            hit.message.ifPresent(m -> player.displayClientMessage(m, true));
        } else {
            entity.spawnAtLocation(worn);
        }
    }

    /** The holder's ticking upgrades, without the ones a modify_backpack_upgrade power turns off. */
    public static <T> List<T> withoutDisabled(@Nullable Entity holder, List<T> upgrades) {
        if (holder == null || upgrades.isEmpty() || !PowerLookup.holdsType(holder, MODIFY_UPGRADE)) return upgrades;
        List<ModifyUpgrade> powers = PowerLookup.active(holder, MODIFY_UPGRADE, ModifyUpgrade.class);
        List<T> out = null;
        for (int i = 0; i < upgrades.size(); i++) {
            T upgrade = upgrades.get(i);
            boolean off = false;
            if (upgrade instanceof IUpgradeWrapper wrapper) {
                for (ModifyUpgrade cfg : powers) if (cfg.disabled && cfg.matches(wrapper.getUpgradeStack())) off = true;
            }
            if (off && out == null) out = new ArrayList<>(upgrades.subList(0, i));
            else if (!off && out != null) out.add(upgrade);
        }
        return out == null ? upgrades : out;
    }

    public static int radius(@Nullable Entity holder, ItemStack upgradeStack, int radius) {
        if (holder == null || !PowerLookup.holdsType(holder, MODIFY_UPGRADE)) return radius;
        double value = radius;
        for (ModifyUpgrade cfg : PowerLookup.active(holder, MODIFY_UPGRADE, ModifyUpgrade.class)) {
            if (!cfg.radiusModifier.isEmpty() && cfg.matches(upgradeStack)) value = AttributeModifierHelper.apply(value, cfg.radiusModifier, holder);
        }
        return (int) Math.max(0, Math.min(64, Math.round(value)));
    }
}
