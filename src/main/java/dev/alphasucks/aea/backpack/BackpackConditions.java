package dev.alphasucks.aea.backpack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.transfer.BackpackSelector;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.IdOrTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeWrapper;

import java.util.List;
import java.util.Optional;

/** The aea:backpack item condition and the aea:has_backpack entity condition. */
final class BackpackConditions {
    private BackpackConditions() {}

    static final List<String> TIERS = List.of("leather", "copper", "iron", "gold", "diamond", "netherite");

    static ResourceLocation tierItem(String tier) {
        return ResourceLocation.fromNamespaceAndPath("sophisticatedbackpacks", tier.equals("leather") ? "backpack" : tier + "_backpack");
    }

    static final Codec<String> TIER = Codec.STRING.comapFlatMap(s -> TIERS.contains(s) ? DataResult.success(s)
        : DataResult.error(() -> "Unknown backpack tier '" + s + "'. Use " + String.join(", ", TIERS) + "."), s -> s);

    private static final Codec<List<String>> TIER_LIST = Codec.either(TIER, TIER.listOf()).xmap(
        e -> e.map(List::of, l -> l), l -> l.size() == 1 ? com.mojang.datafixers.util.Either.left(l.get(0)) : com.mojang.datafixers.util.Either.right(l));

    /**
     * aea:backpack: the item is a backpack, optionally of a "tier", with an enabled "upgrade", holding an item that
     * passes "contains", and as full as "comparison" and "compare_to" say (0 is empty, 1 is full).
     */
    record ItemCfg(Optional<List<String>> tier, Optional<IdOrTag<Item>> upgrade, Optional<ItemCondition> contains,
                   Comparison comparison, Optional<Double> compareTo) {}

    static final class IsBackpack implements ConditionType<ItemCtx, ItemCfg> {
        @Override
        public MapCodec<ItemCfg> codec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                TIER_LIST.optionalFieldOf("tier").forGetter(ItemCfg::tier),
                IdOrTag.codec(Registries.ITEM).optionalFieldOf("upgrade").forGetter(ItemCfg::upgrade),
                LoggedOptionalField.strict("contains", ItemCondition.CODEC).forGetter(ItemCfg::contains),
                Comparison.CODEC.optionalFieldOf("comparison", Comparison.GREATER_EQUAL).forGetter(ItemCfg::comparison),
                Codec.DOUBLE.optionalFieldOf("compare_to").forGetter(ItemCfg::compareTo)
            ).apply(i, ItemCfg::new));
        }

        @Override
        public boolean test(ItemCfg cfg, ItemCtx ctx) {
            ItemStack stack = ctx.stack();
            if (!(stack.getItem() instanceof BackpackItem)) return false;
            if (cfg.tier.isPresent()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                boolean any = false;
                for (String tier : cfg.tier.get()) if (tierItem(tier).equals(id)) any = true;
                if (!any) return false;
            }
            if (cfg.upgrade.isEmpty() && cfg.contains.isEmpty() && cfg.compareTo.isEmpty()) return true;
            Optional<IBackpackWrapper> wrapper = Packs.existing(stack);
            if (cfg.upgrade.isPresent()) {
                if (wrapper.isEmpty() || !hasUpgrade(wrapper.get(), cfg.upgrade.get())) return false;
            }
            if (cfg.contains.isPresent()) {
                if (wrapper.isEmpty() || !contains(wrapper.get().getInventoryHandler(), cfg.contains.get(), ctx)) return false;
            }
            if (cfg.compareTo.isPresent()) {
                return cfg.comparison.compare(Packs.fill(stack), cfg.compareTo.get());
            }
            return true;
        }
    }

    static boolean hasUpgrade(IBackpackWrapper wrapper, IdOrTag<Item> upgrade) {
        for (IUpgradeWrapper u : wrapper.getUpgradeHandler().getSlotWrappers().values()) {
            if (u.isEnabled() && upgrade.matches(u.getUpgradeStack().getItemHolder())) return true;
        }
        return false;
    }

    private static boolean contains(InventoryHandler handler, ItemCondition condition, ItemCtx ctx) {
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack in = handler.getStackInSlot(i);
            if (!in.isEmpty() && condition.test(new ItemCtx(in, ctx.level(), ctx.holder()))) return true;
        }
        return false;
    }

    /** aea:has_backpack: how many of the chosen backpacks the entity has that pass "item_condition" (at least 1 by default). */
    record HasCfg(BackpackSelector backpack, Optional<ItemCondition> itemCondition, Comparison comparison, int compareTo) {}

    static final class HasBackpack implements ConditionType<EntityCtx, HasCfg> {
        @Override
        public MapCodec<HasCfg> codec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                BackpackSelector.CODEC.optionalFieldOf("backpack", BackpackSelector.ALL_BACKPACKS).forGetter(HasCfg::backpack),
                LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(HasCfg::itemCondition),
                Comparison.CODEC.optionalFieldOf("comparison", Comparison.GREATER_EQUAL).forGetter(HasCfg::comparison),
                Codec.INT.optionalFieldOf("compare_to", 1).forGetter(HasCfg::compareTo)
            ).apply(i, HasCfg::new));
        }

        @Override
        public boolean test(HasCfg cfg, EntityCtx ctx) {
            if (!(ctx.entity() instanceof LivingEntity entity)) return cfg.comparison.compare(0, cfg.compareTo);
            int count = 0;
            for (Packs.Found f : Packs.select(entity, cfg.backpack)) {
                if (cfg.itemCondition.isEmpty() || cfg.itemCondition.get().test(new ItemCtx(f.stack(), entity.level(), entity))) count++;
            }
            return cfg.comparison.compare(count, cfg.compareTo);
        }
    }
}
