package dev.alphasucks.aea.compat.addon.power;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.AEA;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * {@code aea:modify_durability_loss}: changes or cancels the durability an item loses while the holder uses or wears it.
 * A fraction left over after the modifiers is the chance of one more point, so 0.85 of a 1 point loss is 0 in 15% of
 * uses. Applied in ItemStackDurabilityMixin.
 */
public final class ModifyDurabilityLossPower extends PowerType<ModifyDurabilityLossPower.Config> {
    public static final ResourceLocation ID = AEA.id("modify_durability_loss");

    public record Config(Optional<ItemCondition> itemCondition, List<AttributeModifier> modifiers, boolean beforeUnbreaking,
                         boolean onlyWhenBreaking, int minDurability, Optional<EntityAction> entityAction, Optional<ItemAction> itemAction) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(Config::itemCondition),
            AttributeModifier.CODEC.optionalFieldOf("modifier").forGetter(c -> Optional.empty()),
            AttributeModifier.LIST_OR_SINGLE.optionalFieldOf("modifiers").forGetter(c -> Optional.of(c.modifiers())),
            Codec.BOOL.optionalFieldOf("before_unbreaking", false).forGetter(Config::beforeUnbreaking),
            Codec.BOOL.optionalFieldOf("only_when_breaking", false).forGetter(Config::onlyWhenBreaking),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("min_durability", 0).forGetter(Config::minDurability),
            LoggedOptionalField.of("entity_action", EntityAction.CODEC).forGetter(Config::entityAction),
            LoggedOptionalField.of("item_action", ItemAction.CODEC).forGetter(Config::itemAction)
        ).apply(i, (cond, one, many, before, breaking, min, entity, item) ->
            new Config(cond, AttributeModifierHelper.flatten(one, many), before, breaking, min, entity, item)));
    }

    /** The loss after the holder's powers for this stage. The powers that changed it are added to {@code changed}. */
    public static int modify(LivingEntity holder, ItemStack stack, int loss, boolean beforeUnbreaking, List<Config> changed) {
        int[] amount = {loss};
        PowerLookup.forEach(holder, ID, Config.class, c -> {
            if (c.beforeUnbreaking != beforeUnbreaking || amount[0] <= 0) return;
            int left = stack.getMaxDamage() - stack.getDamageValue();
            if (c.onlyWhenBreaking && amount[0] < left) return;
            if (c.itemCondition.isPresent() && !c.itemCondition.get().test(new ItemCtx(stack, holder.level(), holder))) return;
            int now = amount[0];
            if (!c.modifiers.isEmpty()) {
                double value = Mth.clamp(AttributeModifierHelper.apply((double) now, c.modifiers, holder), 0, Integer.MAX_VALUE);
                now = (int) value;
                if (holder.getRandom().nextDouble() < value - now) now++;
            }
            if (c.minDurability > 0) now = Math.min(now, Math.max(0, left - c.minDurability));
            if (now == amount[0]) return;
            amount[0] = now;
            changed.add(c);
        });
        return amount[0];
    }

    /** Runs once the loss is on the item. An item that broke anyway is gone, so it gets no item action. */
    public static void runActions(LivingEntity holder, ItemStack stack, List<Config> changed) {
        for (Config c : changed) {
            if (!stack.isEmpty()) c.itemAction.ifPresent(a -> a.run(new ItemCtx(stack, holder.level(), holder)));
            c.entityAction.ifPresent(a -> a.run(EntityCtx.of(holder, holder.level())));
        }
    }
}
