package dev.alphasucks.aea.scale;

import dev.alphasucks.aea.mixin.common.ScaleTypeInvoker;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.scale.ScaleEasing;
import dev.overgrown.apoli.scale.ScaleType;
import dev.overgrown.apoli.scale.ScaleTypes;
import dev.overgrown.apoli.scale.Scales;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Pehkui's scale types that Apoli doesn't have, for both apoli:scale and /scale, and the motion scale for players, whose
 * own speed methods skip Apoli's. Does nothing once Apoli has these types itself. With Pehkui installed Apoli hands
 * its scales over, so every factor here is 1.
 */
public final class ExtraScales {
    private ExtraScales() {}

    /** How far the search for the entity under the crosshair may be widened, in blocks. */
    private static final float MAX_MARGIN = 16.0F;

    private static boolean active;
    private static ScaleType interactionWidth, interactionHeight, viewBobbing, flight, drops, projectiles, explosions;
    /** The furthest any interaction box has stuck out of its entity, so normal play searches no wider than vanilla. */
    private static volatile float margin;

    /** Before any entity exists: scales are kept in arrays as long as the list of types. */
    public static void register() {
        if (ScaleTypes.get(Apoli.id("flight")) != null) return;
        interactionWidth = type("interaction_box_width");
        interactionHeight = type("interaction_box_height");
        viewBobbing = type("view_bobbing", ScaleTypes.MOTION);
        flight = type("flight", ScaleTypes.MOTION);
        drops = type("drops", ScaleTypes.BASE);
        projectiles = type("projectiles", ScaleTypes.BASE);
        explosions = type("explosions", ScaleTypes.BASE);
        active = true;
    }

    private static ScaleType type(String path, ScaleType... parents) {
        ScaleType type = ScaleTypes.register(Apoli.id(path), false);
        if (parents.length > 0) ((ScaleTypeInvoker) (Object) type).aea$multipliedBy(parents);
        return type;
    }

    private static float factor(@Nullable Entity entity, ScaleType type) {
        return factor(entity, type, 1.0F);
    }

    private static float factor(@Nullable Entity entity, ScaleType type, float partialTick) {
        return !active || entity == null || Scales.untouched(entity) ? 1.0F : Scales.applied(entity, type, partialTick);
    }

    public static float motion(Entity entity) {
        return factor(entity, ScaleTypes.MOTION);
    }

    public static float flight(Entity entity) {
        return factor(entity, flight);
    }

    public static float viewBobbing(@Nullable Entity entity, float partialTick) {
        return factor(entity, viewBobbing, partialTick);
    }

    public static float explosions(@Nullable Entity source) {
        return factor(source, explosions);
    }

    public static void dropped(@Nullable Entity item, Entity from) {
        spawned(item, from, drops);
    }

    public static void shot(Entity projectile, @Nullable Entity owner) {
        spawned(projectile, owner, projectiles);
    }

    private static void spawned(@Nullable Entity spawned, @Nullable Entity from, ScaleType type) {
        if (spawned == null || from == null || spawned.level().isClientSide()) return;
        float scale = factor(from, type);
        if (scale != 1.0F && Scales.base(spawned, ScaleTypes.BASE) != scale) {
            Scales.set(spawned, ScaleTypes.BASE, scale, 0, ScaleEasing.LINEAR);
        }
    }

    // ---- interaction box ----

    /** The box that counts for looking at, attacking and using an entity. */
    public static AABB interactionBox(Entity entity, AABB box) {
        float width = factor(entity, interactionWidth), height = factor(entity, interactionHeight);
        if (width == 1.0F && height == 1.0F) return box;
        return box.inflate(box.getXsize() * 0.5 * (width - 1.0F), box.getYsize() * 0.5 * (height - 1.0F),
            box.getZsize() * 0.5 * (width - 1.0F));
    }

    /** Entities are first searched for by their normal box, so the search has to reach as far as the largest one sticks out. */
    public static AABB searchArea(AABB area) {
        float m = margin;
        return m > 0.0F ? area.inflate(m) : area;
    }

    /** Called with an entity's finished scales whenever they are worked out. */
    public static void onResolved(Entity entity, float[] scales) {
        if (!active) return;
        float width = scales[interactionWidth.index()], height = scales[interactionHeight.index()];
        if (width <= 1.0F && height <= 1.0F) return;
        float out = Math.max(entity.getBbWidth() * 0.5F * (width - 1.0F), entity.getBbHeight() * 0.5F * (height - 1.0F));
        if (out > margin) margin = Math.min(out, MAX_MARGIN);
    }
}
