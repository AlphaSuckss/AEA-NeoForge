package dev.alphasucks.aea.compat.addon;

import dev.alphasucks.aea.compat.Reg;
import dev.alphasucks.aea.compat.addon.condition.damage.AttackerActionCondition;
import dev.alphasucks.aea.compat.addon.condition.damage.BlockedByShieldCondition;
import dev.alphasucks.aea.compat.addon.condition.damage.CommandCondition;
import com.mojang.serialization.Dynamic;
import dev.alphasucks.aea.compat.addon.power.ModifyDropsPower;
import dev.alphasucks.aea.compat.addon.power.ModifyDurabilityLossPower;
import dev.alphasucks.aea.compat.addon.power.WalkOnPowderSnowPower;
import dev.alphasucks.aea.hitbox.power.HitboxPartPower;
import dev.overgrown.apoli.condition.ConditionTypes;
import dev.overgrown.apoli.power.LegacyPowerShapes;
import net.minecraft.resources.ResourceLocation;

/** Types from AEA (1.20.1), Apugli, Mob Origins and other addons that the supported packs rely on. */
public final class AddonTypes {
    private AddonTypes() {}

    public static void register() {
        // velocity_immunity, see_invisible, milk_immunity, prevent_spawn_point, mob_ai, mob_pathing, replace_texture, the
        // string types and the gamerule condition are Apoli's now; aea:x falls back to apoli:x.
        Reg.power(HitboxPartPower.ID.toString(), new HitboxPartPower());
        Reg.power("moborigins:walk_on_powder_snow", new WalkOnPowderSnowPower());
        Reg.power("apoli:modify_drops", new ModifyDropsPower());
        Reg.power(ModifyDurabilityLossPower.ID.toString(), new ModifyDurabilityLossPower());
        dev.alphasucks.aea.weather.WeatherVars.register();
        // Apugli's mobs_ignore is Sync's: the mob is the actor of bientity_condition, the reverse of Apoli's.
        Reg.powerAlias("apugli:mobs_ignore", "apoli:mobs_ignore");
        LegacyPowerShapes.register(ResourceLocation.parse("apugli:mobs_ignore"), new LegacyPowerShapes.Shape() {
            @Override
            public <T> Dynamic<T> reshape(Dynamic<T> power) {
                Dynamic<T> condition = power.get("bientity_condition").result().orElse(null);
                if (condition == null) return power;
                return power.set("bientity_condition", power.emptyMap()
                    .set("type", power.createString("apoli:invert"))
                    .set("condition", condition));
            }
        });
        Reg.powerAlias("apoli:damage_immunity", "apoli:invulnerability");

        Reg.conditionAlias(ConditionTypes.DAMAGE, "apoli:damage_type", "apoli:type");
        Reg.condition(ConditionTypes.DAMAGE, "apoli:attacker_action", new AttackerActionCondition());
        Reg.condition(ConditionTypes.DAMAGE, "apoli:command", new CommandCondition());
        Reg.condition(ConditionTypes.DAMAGE, "aea:blocked_by_shield", new BlockedByShieldCondition());
    }
}
