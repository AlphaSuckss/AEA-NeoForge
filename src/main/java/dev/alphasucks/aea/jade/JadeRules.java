package dev.alphasucks.aea.jade;

import dev.overgrown.apoli.strings.StrFill;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.FluidCtx;
import dev.overgrown.apoli.power.PowerLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out what the Jade tooltip powers change for one viewer and one thing looked at. Only the powers with the
 * highest priority apply: their hides add up, the first name and icon win, and all their lines are shown. Text is
 * filled with the power holder's strings.
 */
public final class JadeRules {
    private JadeRules() {}

    public static final class Result {
        public boolean hideTooltip, hideHealth, hideArmor, hidePotionEffects, hideModName;
        public @Nullable Component name;
        public @Nullable ItemStack icon;
        public final List<Component> lines = new ArrayList<>(2);
        private int priority = Integer.MIN_VALUE;

        void add(JadeEdits edits, Entity holder) {
            if (edits.priority() < priority) return;
            if (edits.priority() > priority) {
                priority = edits.priority();
                hideTooltip = hideHealth = hideArmor = hidePotionEffects = hideModName = false;
                name = null;
                icon = null;
                lines.clear();
            }
            hideTooltip |= edits.hideTooltip();
            hideHealth |= edits.hideHealth();
            hideArmor |= edits.hideArmor();
            hidePotionEffects |= edits.hidePotionEffects();
            hideModName |= edits.hideModName();
            if (name == null && edits.displayName().isPresent()) name = StrFill.component(edits.displayName().get(), holder);
            if (icon == null && edits.icon().isPresent()) icon = edits.icon().get();
            for (int i = 0; i < edits.lines().size(); i++) lines.add(StrFill.component(edits.lines().get(i), holder));
        }

        public boolean any() {
            return priority != Integer.MIN_VALUE;
        }
    }

    public static Result forEntity(Player viewer, Entity target) {
        Result result = new Result();
        if (PowerLookup.holdsType(target, JadeTooltipPower.ID)) {
            PowerLookup.forEach(target, JadeTooltipPower.ID, JadeTooltipPower.Config.class, cfg -> {
                if (cfg.entityCondition().isPresent() && !cfg.entityCondition().get().test(EntityCtx.of(viewer, viewer.level()))) return;
                if (cfg.bientityCondition().isPresent() && !cfg.bientityCondition().get().test(BiEntityCtx.of(viewer, target, viewer.level()))) return;
                result.add(cfg.edits(), target);
            });
        }
        if (PowerLookup.holdsType(viewer, JadeViewPower.ID)) {
            PowerLookup.forEach(viewer, JadeViewPower.ID, JadeViewPower.Config.class, cfg -> {
                if (!cfg.targets().contains(JadeViewPower.Target.ENTITY)) return;
                if (cfg.entityCondition().isPresent() && !cfg.entityCondition().get().test(EntityCtx.of(target, target.level()))) return;
                if (cfg.bientityCondition().isPresent() && !cfg.bientityCondition().get().test(BiEntityCtx.of(viewer, target, viewer.level()))) return;
                if (cfg.blockCondition().isPresent() || cfg.fluidCondition().isPresent()) {
                    if (cfg.entityCondition().isEmpty() && cfg.bientityCondition().isEmpty()) return;
                }
                result.add(cfg.edits(), viewer);
            });
        }
        return result;
    }

    public static Result forBlock(Player viewer, BlockPos pos, BlockState state) {
        Result result = new Result();
        if (!PowerLookup.holdsType(viewer, JadeViewPower.ID)) return result;
        PowerLookup.forEach(viewer, JadeViewPower.ID, JadeViewPower.Config.class, cfg -> {
            if (!cfg.targets().contains(JadeViewPower.Target.BLOCK)) return;
            if (cfg.blockCondition().isPresent()) {
                if (!cfg.blockCondition().get().test(new BlockCtx(pos, state, viewer.level(), viewer))) return;
            } else if (hasOtherConditions(cfg)) return;
            result.add(cfg.edits(), viewer);
        });
        return result;
    }

    public static Result forFluid(Player viewer, BlockPos pos, FluidState fluid) {
        Result result = new Result();
        if (!PowerLookup.holdsType(viewer, JadeViewPower.ID)) return result;
        PowerLookup.forEach(viewer, JadeViewPower.ID, JadeViewPower.Config.class, cfg -> {
            if (!cfg.targets().contains(JadeViewPower.Target.FLUID)) return;
            if (cfg.fluidCondition().isPresent()) {
                if (!cfg.fluidCondition().get().test(new FluidCtx(fluid, pos, viewer.level()))) return;
            } else if (hasOtherConditions(cfg)) return;
            result.add(cfg.edits(), viewer);
        });
        return result;
    }

    /** A power with only entity conditions doesn't touch blocks, and one with only a block condition doesn't touch fluids. */
    private static boolean hasOtherConditions(JadeViewPower.Config cfg) {
        return cfg.entityCondition().isPresent() || cfg.bientityCondition().isPresent()
            || cfg.blockCondition().isPresent() || cfg.fluidCondition().isPresent();
    }
}
