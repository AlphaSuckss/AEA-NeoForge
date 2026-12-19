package dev.alphasucks.aea.perceive.client;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.alphasucks.aea.AEA;
import dev.alphasucks.aea.mixin.client.WalkAnimationStateAccessor;
import dev.alphasucks.aea.perceive.PerceiveAsPower;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.PowerLookup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.chat.Component;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client side of aea:perceive_as. The local player's powers are read once a tick. An entity they perceive as something
 * else gets a stand-in: a client-only entity of that type that copies its position, rotation, pose and animations,
 * drawn in its place. Stand-ins not drawn for a couple of seconds are dropped.
 */
public final class PerceiveClient {
    private static final int FORGET_AFTER = 40;
    /** Ticks without being drawn after which a stand-in stops being updated. */
    private static final int SLEEP_AFTER = 5;

    private static List<PerceiveAsPower.Config> active = List.of();
    private static final Map<Integer, StandIn> STAND_INS = new HashMap<>();
    /** What applies to each entity this tick (NOTHING for none), so conditions run once a tick and not every frame. */
    private static final Int2ObjectOpenHashMap<Object> MATCHES = new Int2ObjectOpenHashMap<>();
    private static final Object NOTHING = new Object();
    private static int ticks;
    private static int drawing;

    private static final class StandIn {
        final PerceiveAsPower.Config config;
        final Entity entity;
        int lastDrawn;
        boolean untickable;

        StandIn(PerceiveAsPower.Config config, Entity entity) {
            this.config = config;
            this.entity = entity;
        }
    }

    private PerceiveClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> clear());
        NeoForge.EVENT_BUS.addListener(PerceiveSounds::onPlaySound);
        NeoForge.EVENT_BUS.addListener(PerceiveClient::nameTag);
    }

    public static boolean inUse() {
        return !active.isEmpty();
    }

    static boolean anySounds() {
        return anySounds;
    }

    private static boolean anySounds;

    private static void clear() {
        active = List.of();
        anySounds = false;
        STAND_INS.clear();
        MATCHES.clear();
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        MATCHES.clear();
        active = player == null || level == null ? List.of()
            : PowerLookup.active(player, PerceiveAsPower.ID, PerceiveAsPower.Config.class);
        boolean sounds = false;
        for (int i = 0; i < active.size(); i++) sounds |= active.get(i).sounds();
        anySounds = sounds;
        if (active.isEmpty()) {
            STAND_INS.clear();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        for (Iterator<Map.Entry<Integer, StandIn>> it = STAND_INS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, StandIn> entry = it.next();
            StandIn standIn = entry.getValue();
            Entity real = level.getEntity(entry.getKey());
            if (real == null || standIn.entity.level() != level || ticks - standIn.lastDrawn > FORGET_AFTER
                || !active.contains(standIn.config)) {
                it.remove();
                continue;
            }
            // Out of view: draw() catches it up when it's seen again.
            if (asleep(standIn)) continue;
            copyPose(real, standIn.entity);
            copyState(real, standIn, player);
            if (standIn.entity instanceof LivingEntity && !standIn.untickable) {
                try {
                    standIn.entity.tick();
                } catch (Throwable t) {
                    standIn.untickable = true;
                    AEA.LOGGER.warn("[AEA] perceive_as stand-in {} threw while ticking; its animations are off",
                        standIn.config.entityType(), t);
                }
                copyPose(real, standIn.entity);
            }
            copyAnimation(real, standIn.entity);
        }
    }

    /** Draws what the local player perceives in place of the entity. False if the entity should be drawn as it is. */
    public static boolean draw(EntityRenderDispatcher dispatcher, Entity entity, double x, double y, double z, float yaw,
                               float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (drawing > 0) return false;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer viewer = mc.player;
        if (viewer == null || entity.level() != viewer.level()) return false;
        PerceiveAsPower.Config config = match(viewer, entity);
        if (config == null) return false;
        Entity drawn = entity;
        if (needsStandIn(config, entity)) {
            StandIn standIn = standIn(entity, config, viewer);
            if (standIn == null) return false;
            if (asleep(standIn)) {
                copyPose(entity, standIn.entity);
                copyState(entity, standIn, viewer);
                copyAnimation(entity, standIn.entity);
            }
            standIn.lastDrawn = ticks;
            drawn = standIn.entity;
        } else if (config.scale() == 1.0F) return false;
        drawing++;
        try {
            float scale = config.scale();
            if (scale == 1.0F) dispatcher.render(drawn, x, y, z, yaw, partialTick, pose, buffers, light);
            else {
                pose.pushPose();
                pose.translate(x, y, z);
                pose.scale(scale, scale, scale);
                dispatcher.render(drawn, 0, 0, 0, yaw, partialTick, pose, buffers, light);
                pose.popPose();
            }
        } finally {
            drawing--;
        }
        return true;
    }

    private static boolean asleep(StandIn standIn) {
        return ticks - standIn.lastDrawn > SLEEP_AFTER;
    }

    private static boolean needsStandIn(PerceiveAsPower.Config config, Entity entity) {
        EntityType<?> type = config.entityType();
        return type != null && type != entity.getType() || config.nbt().isPresent();
    }

    /** A new name on an entity that keeps its own look; a stand-in carries its name itself. */
    private static void nameTag(RenderNameTagEvent event) {
        if (active.isEmpty()) return;
        Entity entity = event.getEntity();
        // Stand-ins have negative ids.
        if (entity.getId() < 0) return;
        PerceiveAsPower.Config config = perceived(entity);
        if (config == null || config.name().isEmpty() || needsStandIn(config, entity)) return;
        Minecraft mc = Minecraft.getInstance();
        event.setContent(StrFill.component(config.name().get(), mc.player));
        if (mc.crosshairPickEntity == entity && event.canRender().isDefault()) event.setCanRender(TriState.TRUE);
    }

    /** The perceive_as that applies to an entity for the local player, or null. */
    @Nullable
    public static PerceiveAsPower.Config perceived(Entity entity) {
        if (active.isEmpty()) return null;
        LocalPlayer viewer = Minecraft.getInstance().player;
        return viewer == null || entity.level() != viewer.level() ? null : match(viewer, entity);
    }

    /** The name the local player perceives an entity by, for Jade, or null when it's not perceived as anything else. */
    @Nullable
    public static Component perceivedName(Entity entity) {
        PerceiveAsPower.Config config = perceived(entity);
        if (config == null) return null;
        LocalPlayer viewer = Minecraft.getInstance().player;
        if (config.name().isPresent()) return StrFill.component(config.name().get(), viewer);
        EntityType<?> type = config.entityType();
        return type != null && type != entity.getType() ? type.getDescription() : null;
    }

    /** The stand-in for an entity, made if it isn't in view and so has none, or null when it keeps its own look. */
    @Nullable
    static Entity standInOf(Entity entity, PerceiveAsPower.Config config) {
        LocalPlayer viewer = Minecraft.getInstance().player;
        if (viewer == null || !needsStandIn(config, entity)) return null;
        StandIn standIn = standIn(entity, config, viewer);
        return standIn == null ? null : standIn.entity;
    }

    @Nullable
    private static PerceiveAsPower.Config match(LocalPlayer viewer, Entity entity) {
        Object known = MATCHES.get(entity.getId());
        if (known == null) {
            known = find(viewer, entity);
            MATCHES.put(entity.getId(), known == null ? NOTHING : known);
        }
        return known instanceof PerceiveAsPower.Config config ? config : null;
    }

    @Nullable
    private static PerceiveAsPower.Config find(LocalPlayer viewer, Entity entity) {
        List<PerceiveAsPower.Config> configs = active;
        for (int i = 0; i < configs.size(); i++) {
            PerceiveAsPower.Config config = configs.get(i);
            if (config.entityCondition().isPresent()
                && !config.entityCondition().get().test(EntityCtx.of(entity, entity.level()))) continue;
            if (config.bientityCondition().isPresent()
                && !config.bientityCondition().get().test(BiEntityCtx.of(viewer, entity, viewer.level()))) continue;
            return config.scale() != 1.0F || config.sounds() || config.name().isPresent() || needsStandIn(config, entity) ? config : null;
        }
        return null;
    }

    @Nullable
    private static StandIn standIn(Entity real, PerceiveAsPower.Config config, LocalPlayer viewer) {
        StandIn standIn = STAND_INS.get(real.getId());
        if (standIn != null && standIn.config == config && standIn.entity.level() == real.level()) return standIn;
        Entity created = create(real, config);
        if (created == null) {
            STAND_INS.remove(real.getId());
            return null;
        }
        standIn = new StandIn(config, created);
        copyPose(real, created);
        copyState(real, standIn, viewer);
        copyAnimation(real, created);
        STAND_INS.put(real.getId(), standIn);
        return standIn;
    }

    @Nullable
    private static Entity create(Entity real, PerceiveAsPower.Config config) {
        try {
            EntityType<?> type = config.entityType() != null ? config.entityType() : real.getType();
            Entity entity = type.create(real.level());
            if (entity == null) return null;
            if (entity.getType() == real.getType()) copyLook(real, entity);
            config.nbt().ifPresent(nbt -> {
                CompoundTag merged = entity.saveWithoutId(new CompoundTag());
                merged.merge(nbt);
                entity.load(merged);
            });
            entity.setId(Integer.MIN_VALUE + real.getId());
            entity.setSilent(true);
            entity.setNoGravity(true);
            entity.noPhysics = true;
            return entity;
        } catch (Exception e) {
            AEA.LOGGER.debug("[AEA] perceive_as couldn't make a {}: {}", config.entityType(), e.toString());
            return null;
        }
    }

    /** For "nbt" on an entity's own type: starts from how it looks now, such as a sheep's colour and a zombie's armor. */
    private static void copyLook(Entity real, Entity standIn) {
        var values = real.getEntityData().getNonDefaultValues();
        if (values != null) standIn.getEntityData().assignValues(values);
        if (!(real instanceof LivingEntity from) || !(standIn instanceof LivingEntity to)) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack worn = from.getItemBySlot(slot);
            if (!worn.isEmpty()) to.setItemSlot(slot, worn.copy());
        }
    }

    private static void copyPose(Entity real, Entity standIn) {
        standIn.setPos(real.getX(), real.getY(), real.getZ());
        standIn.xo = real.xo;
        standIn.yo = real.yo;
        standIn.zo = real.zo;
        standIn.xOld = real.xOld;
        standIn.yOld = real.yOld;
        standIn.zOld = real.zOld;
        standIn.setYRot(real.getYRot());
        standIn.setXRot(real.getXRot());
        standIn.yRotO = real.yRotO;
        standIn.xRotO = real.xRotO;
        standIn.tickCount = real.tickCount;
        // Here and not in copyState: the stand-in's own tick puts its fire out.
        standIn.setRemainingFireTicks(real.isOnFire() ? 1 : 0);
        if (standIn instanceof LivingEntity to && real instanceof LivingEntity from) {
            to.yBodyRot = from.yBodyRot;
            to.yBodyRotO = from.yBodyRotO;
            to.yHeadRot = from.yHeadRot;
            to.yHeadRotO = from.yHeadRotO;
            to.hurtTime = from.hurtTime;
            to.deathTime = from.deathTime;
        }
    }

    private static void copyState(Entity real, StandIn holder, LocalPlayer viewer) {
        Entity standIn = holder.entity;
        standIn.setDeltaMovement(real.getDeltaMovement());
        // These two do real work even when nothing changes: a search for the block below, and attribute modifiers.
        if (standIn.onGround() != real.onGround()) standIn.setOnGround(real.onGround());
        standIn.setPose(real.getPose());
        standIn.setShiftKeyDown(real.isShiftKeyDown());
        if (standIn.isSprinting() != real.isSprinting()) standIn.setSprinting(real.isSprinting());
        standIn.setInvisible(real.isInvisibleTo(viewer));
        standIn.setCustomName(holder.config.name().isPresent() ? StrFill.component(holder.config.name().get(), viewer) : real.getCustomName());
        standIn.setCustomNameVisible(real.isCustomNameVisible()
            || standIn.hasCustomName() && net.minecraft.client.Minecraft.getInstance().crosshairPickEntity == real);
    }

    private static void copyAnimation(Entity real, Entity standIn) {
        if (!(standIn instanceof LivingEntity to) || !(real instanceof LivingEntity from)) return;
        WalkAnimationState source = from.walkAnimation;
        WalkAnimationState target = to.walkAnimation;
        ((WalkAnimationStateAccessor) target).aea$setSpeedOld(((WalkAnimationStateAccessor) source).aea$getSpeedOld());
        target.setSpeed(source.speed());
        ((WalkAnimationStateAccessor) target).aea$setPosition(source.position());
        to.oAttackAnim = from.oAttackAnim;
        to.attackAnim = from.attackAnim;
    }
}
