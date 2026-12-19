package dev.alphasucks.aea.dummy;

import dev.alphasucks.aea.AEA;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The aeaDummyPowers gamerule for MmmMmmMmmMmm's target dummy. 1 names the power under each damage number, 2 adds what
 * each modify_damage power added, 3 also sends a summary of the fight to the attacker's chat once they stop hitting
 * for 5 seconds. aeaDummyOwnPowers only names the attacker's own powers. Only players the dummy already shows numbers
 * to get any of this.
 */
public final class DummyPowers {
    private DummyPowers() {}

    /** Whether the dummy mod is installed; nothing touches its classes otherwise. */
    public static final boolean PRESENT = ModList.get().isLoaded("dummmmmmy");

    public static GameRules.Key<GameRules.IntegerValue> POWERS;
    public static GameRules.Key<GameRules.BooleanValue> OWN_POWERS;

    private static final DecimalFormat NUMBER = new DecimalFormat("0.#");
    private static final int SHOWN_SHARES = 3;
    private static final int FIGHT_END_TICKS = 100;

    /** One power's part of a hit: its id, holder, label such as "+4" or "x1.5", and how much it added before armor. */
    public record Share(ResourceLocation power, Entity holder, String label, float added) {}

    private record Hit(Entity dummy, float damage, @Nullable ResourceLocation cause, @Nullable Entity causeHolder,
                       @Nullable String damageType, List<Share> shares, float before, float after) {}

    private static final class Fight {
        final int dummy;
        final long start;
        long last;
        float total;
        final Map<String, Float> byPower = new LinkedHashMap<>();

        Fight(int dummy, long now) {
            this.dummy = dummy;
            this.start = now;
            this.last = now;
        }
    }

    private static Hit current;
    private static int sharesFor = Integer.MIN_VALUE;
    private static long sharesTick;
    private static List<Share> shares = List.of();
    private static float sharesBefore, sharesAfter;
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    public static void register() {
        if (!PRESENT) return;
        POWERS = GameRules.register("aeaDummyPowers", GameRules.Category.MISC,
            GameRules.IntegerValue.create(0, (server, value) -> {
                if (value.get() > 0) PowerCause.armAttribution();
            }));
        OWN_POWERS = GameRules.register("aeaDummyOwnPowers", GameRules.Category.MISC, GameRules.BooleanValue.create(false));
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> {
            if (e.getServer().getGameRules().getInt(POWERS) > 0) PowerCause.armAttribution();
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> FIGHTS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            FIGHTS.clear();
            current = null;
            shares = List.of();
            sharesFor = Integer.MIN_VALUE;
        });
        AEA.LOGGER.info("[AEA] MmmMmmMmmMmm found: the aeaDummyPowers gamerule is on.");
    }

    private static EntityType<?> dummyType;

    private static EntityType<?> dummyType() {
        if (dummyType == null) dummyType = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("dummmmmmy", "target_dummy"));
        return dummyType;
    }

    public static void registerPayloads(net.neoforged.bus.api.IEventBus modBus) {
        if (!PRESENT) return;
        modBus.addListener(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent.class, e ->
            e.registrar("1").optional().playToClient(DummyLinesPayload.TYPE, DummyLinesPayload.CODEC, (payload, ctx) -> {
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) dev.alphasucks.aea.dummy.client.DummyClient.accept(payload);
            }));
    }

    public static int level(ServerLevel level) {
        return POWERS == null ? 0 : Mth.clamp(level.getGameRules().getInt(POWERS), 0, 3);
    }

    /** Whether a hit on this entity needs the modify_damage breakdown. Cheap when the gamerule is below 2. */
    public static boolean wantsShares(LivingEntity target) {
        return PRESENT && target.getType() == dummyType() && target.level() instanceof ServerLevel level && level(level) >= 2;
    }

    /** Called with each modify_damage power's part of a hit on a dummy, before the dummy shows it. */
    public static void shares(LivingEntity target, List<Share> list, float before, float after) {
        sharesFor = target.getId();
        sharesTick = target.level().getGameTime();
        shares = list;
        sharesBefore = before;
        sharesAfter = after;
    }

    /** Called when the dummy starts showing a number. */
    public static void begin(Entity dummy, float damage, @Nullable DamageSource source) {
        current = null;
        if (!(dummy.level() instanceof ServerLevel level) || level(level) == 0) return;
        boolean fresh = sharesFor == dummy.getId() && sharesTick == level.getGameTime();
        List<Share> hitShares = fresh && damage > 0 ? shares : List.of();
        String type = source == null ? null : source.typeHolder().unwrapKey().map(k -> k.location().getPath()).orElse(null);
        current = new Hit(dummy, damage, PowerCause.powerId(), PowerCause.holder(), type, hitShares,
            fresh ? sharesBefore : damage, fresh ? sharesAfter : damage);
        sharesFor = Integer.MIN_VALUE;
        shares = List.of();
    }

    public static void end() {
        current = null;
    }

    /** Called right after the dummy sends a number to a player: sends that player the lines for it. */
    public static void sent(ServerPlayer player, boolean crit) {
        Hit hit = current;
        if (hit == null || !(player.level() instanceof ServerLevel level)) return;
        int lvl = level(level);
        boolean own = level.getGameRules().getBoolean(OWN_POWERS);
        List<Component> lines = new ArrayList<>(2);
        boolean showCause = hit.cause != null && (!own || hit.causeHolder == player);
        MutableComponent first = showCause ? name(hit.cause).copy().withStyle(ChatFormatting.GOLD) : Component.empty();
        if (hit.damageType != null && hit.damage > 0) {
            if (showCause) first.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
            first.append(Component.literal(hit.damageType).withStyle(ChatFormatting.GRAY));
        }
        if (crit) first.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
            .append(Component.translatable("aea.dummy.crit").withStyle(ChatFormatting.RED));
        if (!first.getSiblings().isEmpty() || !first.getString().isEmpty()) lines.add(first);
        if (lvl >= 2) {
            List<Share> list = visible(hit.shares, own, player);
            for (int i = 0; i < list.size() && i < SHOWN_SHARES; i++) {
                Share share = list.get(i);
                lines.add(Component.literal(share.label + " ").withStyle(share.added >= 0 ? ChatFormatting.GREEN : ChatFormatting.AQUA)
                    .append(name(share.power).copy().withStyle(ChatFormatting.WHITE)));
            }
            if (list.size() > SHOWN_SHARES) {
                lines.add(Component.translatable("aea.dummy.more", list.size() - SHOWN_SHARES).withStyle(ChatFormatting.GRAY));
            }
        }
        if (!lines.isEmpty()) PacketDistributor.sendToPlayer(player, new DummyLinesPayload(hit.dummy.getId(), lines));
        if (lvl >= 3 && hit.damage > 0) record(player, hit, own, level.getGameTime());
    }

    private static List<Share> visible(List<Share> all, boolean own, ServerPlayer player) {
        List<Share> out = new ArrayList<>(all.size());
        for (int i = 0; i < all.size(); i++) {
            Share s = all.get(i);
            if (Math.abs(s.added) < 0.005F || own && s.holder != player) continue;
            out.add(s);
        }
        out.sort((a, b) -> Float.compare(Math.abs(b.added), Math.abs(a.added)));
        return out;
    }

    public static Component name(ResourceLocation power) {
        Power loaded = ApoliPowers.get(power);
        if (loaded == null || loaded.hidden()) return Component.literal(power.toString());
        return loaded.displayName(power);
    }

    public static String number(double value) {
        synchronized (NUMBER) {
            return NUMBER.format(value);
        }
    }

    /**
     * Splits the damage shown between the powers: each modify_damage power gets what it added, scaled to the damage
     * after armor, and the rest goes to the power that dealt it, or "No power".
     */
    private static void record(ServerPlayer player, Hit hit, boolean own, long now) {
        Fight fight = FIGHTS.get(player.getUUID());
        if (fight == null || fight.dummy != hit.dummy.getId()) {
            if (fight != null) summarize(player, fight);
            fight = new Fight(hit.dummy.getId(), now);
            FIGHTS.put(player.getUUID(), fight);
        }
        fight.last = now;
        fight.total += hit.damage;
        float scale = hit.after > 0 ? hit.damage / hit.after : 0;
        float rest = hit.damage;
        for (int i = 0; i < hit.shares.size(); i++) {
            Share s = hit.shares.get(i);
            if (s.added <= 0) continue;
            float part = Math.min(rest, s.added * scale);
            rest -= part;
            fight.byPower.merge(key(s.power, s.holder, own, player), part, Float::sum);
        }
        String cause = hit.cause == null ? "" : key(hit.cause, hit.causeHolder, own, player);
        if (rest > 0) fight.byPower.merge(cause, rest, Float::sum);
    }

    private static String key(ResourceLocation power, @Nullable Entity holder, boolean own, ServerPlayer player) {
        return own && holder != player ? "*" : power.toString();
    }

    private static void tick(MinecraftServer server) {
        if (FIGHTS.isEmpty() || server.getTickCount() % 10 != 0) return;
        for (Iterator<Map.Entry<UUID, Fight>> it = FIGHTS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Fight> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (player.level().getGameTime() - e.getValue().last < FIGHT_END_TICKS) continue;
            it.remove();
            summarize(player, e.getValue());
        }
    }

    private static void summarize(ServerPlayer player, Fight fight) {
        if (fight.total <= 0) return;
        float seconds = Math.max(1, fight.last - fight.start + 10) / 20.0F;
        player.sendSystemMessage(Component.translatable("aea.dummy.summary", number(fight.total), number(seconds),
            number(fight.total / seconds)).withStyle(ChatFormatting.GOLD));
        List<Map.Entry<String, Float>> rows = new ArrayList<>(fight.byPower.entrySet());
        rows.sort((a, b) -> Float.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Float> row : rows) {
            Component label = row.getKey().isEmpty() ? Component.translatable("aea.dummy.no_power")
                : row.getKey().equals("*") ? Component.translatable("aea.dummy.other_powers")
                : name(ResourceLocation.parse(row.getKey()));
            int percent = Math.round(row.getValue() * 100 / fight.total);
            player.sendSystemMessage(Component.literal("  ").append(label.copy().withStyle(ChatFormatting.WHITE))
                .append(Component.literal("  " + number(row.getValue()) + "  " + percent + "%").withStyle(ChatFormatting.GRAY)));
        }
    }
}
