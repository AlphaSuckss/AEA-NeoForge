package dev.alphasucks.aea.jade.client;

import dev.alphasucks.aea.jade.JadeRules;
import dev.alphasucks.aea.perceive.client.PerceiveClient;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.builtin.PreventEntityRenderHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LiquidBlock;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.IBoxElement;
import snownee.jade.api.ui.IElementHelper;

/**
 * Jade support: aea:modify_jade_tooltip, aea:modify_jade_view, the names aea:perceive_as gives, and no
 * tooltip for entities apoli:prevent_entity_render hides from the viewer.
 * Jade only loads this class when it's installed; nothing else in AEA refers to it.
 */
@WailaPlugin("aea")
public final class AeaJadePlugin implements IWailaPlugin {
    private static final ResourceLocation LINES = ResourceLocation.fromNamespaceAndPath("aea", "jade_lines");

    private static Object lastTarget;
    private static long lastTick = Long.MIN_VALUE;
    private static JadeRules.Result lastResult;

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addRayTraceCallback(1000, (hit, accessor, original) -> {
            if (accessor == null) return null;
            if (accessor instanceof EntityAccessor e) {
                if (PowerLookup.holdsType(accessor.getPlayer(), ApoliIds.PREVENT_ENTITY_RENDER)
                    && PreventEntityRenderHandler.shouldHide(accessor.getPlayer(), e.getEntity())) return null;
            }
            JadeRules.Result result = rules(accessor);
            return result != null && result.hideTooltip ? null : accessor;
        });
        registration.addTooltipCollectedCallback(1000, AeaJadePlugin::collected);
    }

    private static JadeRules.Result rules(Accessor<?> accessor) {
        Player viewer = accessor.getPlayer();
        if (viewer == null) return null;
        Object target = accessor instanceof EntityAccessor e ? (Object) e.getEntity().getId()
            : accessor instanceof BlockAccessor b ? b.getPosition().immutable() : null;
        if (target == null) return null;
        long tick = viewer.level().getGameTime();
        if (tick == lastTick && target.equals(lastTarget)) return lastResult;
        JadeRules.Result result;
        if (accessor instanceof EntityAccessor e) result = JadeRules.forEntity(viewer, e.getEntity());
        else {
            BlockAccessor b = (BlockAccessor) accessor;
            result = b.getBlock() instanceof LiquidBlock
                ? JadeRules.forFluid(viewer, b.getPosition(), b.getBlockState().getFluidState())
                : JadeRules.forBlock(viewer, b.getPosition(), b.getBlockState());
        }
        lastTarget = target;
        lastTick = tick;
        lastResult = result;
        return result;
    }

    private static void collected(IBoxElement root, Accessor<?> accessor) {
        ITooltip tooltip = root.getTooltip();
        Entity entity = accessor instanceof EntityAccessor e ? e.getEntity() : null;
        JadeRules.Result result = rules(accessor);
        Component name = result != null ? result.name : null;
        if (name == null && entity != null) name = PerceiveClient.perceivedName(entity);
        if (name != null) tooltip.replace(JadeIds.CORE_OBJECT_NAME, IThemeHelper.get().title(name));
        if (result == null || !result.any()) return;
        if (result.hideHealth) tooltip.remove(JadeIds.MC_ENTITY_HEALTH);
        if (result.hideArmor) tooltip.remove(JadeIds.MC_ENTITY_ARMOR);
        if (result.hidePotionEffects) tooltip.remove(JadeIds.MC_POTION_EFFECTS);
        if (result.hideModName) tooltip.remove(JadeIds.CORE_MOD_NAME);
        for (int i = 0; i < result.lines.size(); i++) addLine(tooltip, result.lines.get(i));
        if (result.icon != null) root.setIcon(IElementHelper.get().item(result.icon));
    }

    /** Adds a line above the mod name, which Jade keeps last. */
    private static void addLine(ITooltip tooltip, Component line) {
        boolean modName = !tooltip.get(JadeIds.CORE_MOD_NAME).isEmpty();
        tooltip.add(modName ? Math.max(0, tooltip.size() - 1) : tooltip.size(), line, LINES);
    }
}
