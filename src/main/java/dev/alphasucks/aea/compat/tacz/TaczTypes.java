package dev.alphasucks.aea.compat.tacz;

import dev.alphasucks.aea.AEA;
import dev.alphasucks.aea.compat.Reg;
import dev.overgrown.apoli.condition.ConditionTypes;

/**
 * What AEA still adds for TaCZ (Timeless and Classics Zero): aea:modify_gun's damage, fire rate, recoil and headshot
 * fields, and aea:prevent_gun_use. The gun conditions, refill_ammo and the action_on_gun_* powers are Apoli's now, and
 * aea:x falls back to apoli:x. Only called when TaCZ is installed; nothing else in AEA refers to this package.
 */
public final class TaczTypes {
    private TaczTypes() {}

    public static void register() {
        Reg.power(ModifyGunPower.ID.toString(), new ModifyGunPower());
        ModifyGunPower.register();
        Reg.power(PreventGunUsePower.ID.toString(), new PreventGunUsePower());
        PreventGunUsePower.register();
        Reg.conditionAlias(ConditionTypes.ENTITY, "aea:aiming_gun", "apoli:aiming");
        Reg.powerAlias("aea:action_on_bullet_hit_block", "apoli:action_on_gun_block_hit");
        AEA.LOGGER.info("[AEA] TaCZ found: aea:modify_gun and aea:prevent_gun_use are on.");
    }
}
