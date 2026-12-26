package dev.alphasucks.aea.compat;

import dev.alphasucks.aea.AEA;
import dev.alphasucks.aea.compat.addon.AddonTypes;
import dev.alphasucks.aea.compat.legacy.LegacyTypes;
import dev.alphasucks.aea.compat.sync.SyncTypes;
import dev.overgrown.apoli.alias.NamespaceAlias;
import com.mojang.serialization.Dynamic;
import dev.overgrown.apoli.condition.ConditionTypes;
import dev.overgrown.apoli.power.LegacyPowerShapes;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import net.minecraft.resources.ResourceLocation;

/**
 * Registers everything AEA adds to Overgrown's Apoli:
 * <ul>
 *   <li>the {@code sync:} namespace (Sync 1.11.8 forward port — Overgrown's improved implementations are used where they exist);</li>
 *   <li>Apoli 2.9.2 / Origins 1.10.2 types Overgrown dropped;</li>
 *   <li>addon types the supported packs use (AEA, Apugli, Mob Origins, ...).</li>
 * </ul>
 */
public final class AEATypes {
    private AEATypes() {}

    public static void registerAll() {
        int before = PowerTypeRegistry.view().size();

        // sync:x / aea:x fall back to apoli:x — Overgrown's Apoli already ships the newer versions of most Sync types.
        NamespaceAlias.addAlias("sync", "apoli");
        NamespaceAlias.addAlias("aea", "apoli");

        SyncTypes.register();
        LegacyTypes.register();
        AddonTypes.register();
        dev.alphasucks.aea.mindcontrol.MindControlTypes.register();
        dev.alphasucks.aea.transfer.TransferTypes.register();
        if (net.neoforged.fml.ModList.get().isLoaded("sophisticatedbackpacks")) dev.alphasucks.aea.backpack.BackpackCompat.register();
        dev.alphasucks.aea.minion.MinionNames.register();
        Reg.action(dev.overgrown.apoli.action.ActionTypes.BLOCK, "aea:extra_block_ticks", new dev.alphasucks.aea.boost.ExtraBlockTicksAction());
        Reg.action(dev.overgrown.apoli.action.ActionTypes.ENTITY, "aea:minecart_speed", new dev.alphasucks.aea.boost.MinecartSpeedAction());
        Reg.power(dev.alphasucks.aea.jade.JadeTooltipPower.ID.toString(), new dev.alphasucks.aea.jade.JadeTooltipPower());
        Reg.power(dev.alphasucks.aea.jade.JadeViewPower.ID.toString(), new dev.alphasucks.aea.jade.JadeViewPower());
        Reg.powerAlias("sync:modify_jade_tooltip", dev.alphasucks.aea.jade.JadeTooltipPower.ID.toString());
        Reg.power(dev.alphasucks.aea.perceive.PerceiveAsPower.ID.toString(), new dev.alphasucks.aea.perceive.PerceiveAsPower());
        Reg.powerAlias("aea:modify_entity_render", dev.alphasucks.aea.perceive.PerceiveAsPower.ID.toString());
        // Optional mods: their classes are only loaded past these checks.
        if (net.neoforged.fml.ModList.get().isLoaded("tacz")) dev.alphasucks.aea.compat.tacz.TaczTypes.register();
        if (net.neoforged.fml.ModList.get().isLoaded("spell_engine")) spellEngineAliases();
        if (net.neoforged.fml.ModList.get().isLoaded("appleskin")) dev.alphasucks.aea.compat.appleskin.AppleSkinCompat.register();

        AEA.LOGGER.info("[AEA] Registered {} extra power type(s) plus legacy actions/conditions.", PowerTypeRegistry.view().size() - before);
    }

    /**
     * AEA's Spell Engine types are Apoli's now. These three had other names: aea:grant_spell is apoli:spells (whose
     * list is "spells" and whose "always" defaults to false), aea:knows_spell is apoli:has_spell and aea:spell_damage
     * is apoli:spell.
     */
    private static void spellEngineAliases() {
        Reg.powerAlias("aea:grant_spell", "apoli:spells");
        LegacyPowerShapes.register(ResourceLocation.parse("aea:grant_spell"), new LegacyPowerShapes.Shape() {
            @Override
            public <T> Dynamic<T> reshape(Dynamic<T> power) {
                Dynamic<T> out = power;
                if (out.get("spells").result().isEmpty()) {
                    Dynamic<T> spell = out.get("spell").result().orElse(null);
                    if (spell != null) {
                        out = out.remove("spell").set("spells", spell.asString().result().isPresent()
                            ? out.createList(java.util.stream.Stream.of(spell)) : spell);
                    }
                }
                if (out.get("always").result().isEmpty()) out = out.set("always", out.createBoolean(true));
                return out;
            }
        });
        Reg.conditionAlias(ConditionTypes.ENTITY, "aea:knows_spell", "apoli:has_spell");
        Reg.conditionAlias(ConditionTypes.DAMAGE, "aea:spell_damage", "apoli:spell");
    }
}
