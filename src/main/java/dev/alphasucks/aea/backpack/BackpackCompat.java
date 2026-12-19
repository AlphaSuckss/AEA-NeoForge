package dev.alphasucks.aea.backpack;

import dev.alphasucks.aea.AEA;
import dev.alphasucks.aea.compat.Reg;
import dev.alphasucks.aea.transfer.Backpacks;
import dev.alphasucks.aea.transfer.BackpackSelector;
import dev.overgrown.apoli.action.ActionTypes;
import dev.overgrown.apoli.action.builtin.entity.InventoryAction;
import dev.overgrown.apoli.condition.ConditionTypes;
import dev.overgrown.apoli.condition.builtin.entity.InventoryCondition;
import dev.overgrown.apoli.data.expr.ExprVars;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/** Sophisticated Backpacks support. Only called when the mod is installed. */
public final class BackpackCompat {
    private BackpackCompat() {}

    public static void register() {
        Backpacks.install((entity, selector) -> {
            List<Packs.Found> found = Packs.select(entity, selector);
            List<dev.alphasucks.aea.transfer.ItemStore> out = new ArrayList<>(found.size());
            for (Packs.Found f : found) out.add(new PackStore(Packs.wrapper(f.stack())));
            return out;
        });
        Reg.condition(ConditionTypes.ENTITY, "aea:inventory", new BackpackInventoryTypes.Condition(new InventoryCondition()));
        Reg.action(ActionTypes.ENTITY, "aea:inventory_action", new BackpackInventoryTypes.Action(new InventoryAction()));
        Reg.action(ActionTypes.ENTITY, "aea:open_backpack", new OpenBackpack.SelfAction());
        Reg.action(ActionTypes.BI_ENTITY, "aea:open_backpack", new OpenBackpack.OtherAction());
        Reg.condition(ConditionTypes.ITEM, "aea:backpack", new BackpackConditions.IsBackpack());
        Reg.condition(ConditionTypes.ENTITY, "aea:has_backpack", new BackpackConditions.HasBackpack());
        Reg.power(BackpackPowers.ACTION_ON.toString(), new BackpackPowers.ActionOnPower());
        Reg.power(BackpackPowers.PREVENT.toString(), new BackpackPowers.PreventPower());
        Reg.power(BackpackPowers.MODIFY_UPGRADE.toString(), new BackpackPowers.ModifyUpgradePower());
        Reg.power(BackpackPower.ID.toString(), new BackpackPower());
        ExprVars.register("backpack_fill", (e, c, l, v) -> {
            if (!(e instanceof LivingEntity living)) return 0;
            List<Packs.Found> found = Packs.select(living, BackpackSelector.ANY);
            return found.isEmpty() ? 0 : Packs.fill(found.get(0).stack());
        });
        ExprVars.register("backpack_count", (e, c, l, v) -> e instanceof LivingEntity living ? Packs.all(living).size() : 0);
        BackpackPower.register();
        BackpackPowers.registerEvents();
        AEA.LOGGER.info("[AEA] Sophisticated Backpacks found: backpack support is on.");
    }
}
