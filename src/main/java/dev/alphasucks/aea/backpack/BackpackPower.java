package dev.alphasucks.aea.backpack;

import com.google.common.collect.MapMaker;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ITickableUpgrade;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * aea:backpack: a backpack with no item, so it can't be dropped or lost. The mod sees it as worn, so its upgrades work
 * and other players' "open backpack" key can reach it, but it doesn't count toward the too-many-backpacks slowness.
 * Its contents are saved under an id made from the player and the power, so they stay when the power is lost and come
 * back with it. "upgrades" are put in once; with "lock_upgrades" they can't be taken out or changed. "visible" draws it
 * on the player's back. Open it with aea:open_backpack and the power's id as "backpack".
 */
public final class BackpackPower extends PowerType<BackpackPower.Config> {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("aea", "backpack");
    static final String SHOWN = "aea_power";
    static final String HIDDEN = "aea_power_hidden";
    private static final String GIVEN = "aea_backpack_upgrades_given";

    public record Config(String tier, int mainColor, int accentColor, List<Item> upgrades, boolean lockUpgrades, boolean visible) {}

    private static final Codec<Integer> COLOR = Codec.either(Codec.INT, Codec.STRING.comapFlatMap(s -> {
        String hex = s.startsWith("#") ? s.substring(1) : s;
        try {
            return DataResult.success(Integer.parseInt(hex, 16) & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "Not a colour: " + s);
        }
    }, i -> String.format("#%06X", i))).xmap(e -> e.map(i -> i, i -> i), Either::right);

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            BackpackConditions.TIER.optionalFieldOf("tier", "leather").forGetter(Config::tier),
            COLOR.optionalFieldOf("main_color", 0xCC613A).forGetter(Config::mainColor),
            COLOR.optionalFieldOf("accent_color", 0x622E1A).forGetter(Config::accentColor),
            BuiltInRegistries.ITEM.byNameCodec().listOf().optionalFieldOf("upgrades", List.of()).forGetter(Config::upgrades),
            Codec.BOOL.optionalFieldOf("lock_upgrades", false).forGetter(Config::lockUpgrades),
            Codec.BOOL.optionalFieldOf("visible", true).forGetter(Config::visible)
        ).apply(i, Config::new));
    }

    static boolean isPowerHandler(String handler) {
        return SHOWN.equals(handler) || HIDDEN.equals(handler);
    }

    /** Set while the mod counts backpacks for its slowness, so power backpacks are left out. */
    public static final ThreadLocal<Boolean> COUNTING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private record Made(Config config, ItemStack stack) {}

    private static final class PerPlayer {
        int tick = Integer.MIN_VALUE;
        List<ResourceLocation> held = List.of();
        Set<String> shown = Set.of();
        Set<String> hidden = Set.of();
        final Map<String, Made> stacks = new HashMap<>(2);
        final Map<String, Config> configs = new HashMap<>(2);
    }

    /** By identity (weakKeys does that): in singleplayer the client's and the server's player have the same id, so they are equal. */
    private static final Map<Player, PerPlayer> PLAYERS = new MapMaker().weakKeys().makeMap();
    private static final Map<ItemStack, Config> STACKS = Collections.synchronizedMap(new WeakHashMap<>());

    private static PerPlayer refresh(Player player) {
        PerPlayer data = PLAYERS.computeIfAbsent(player, p -> new PerPlayer());
        PowerContainer container = PowerContainer.of(player);
        List<ResourceLocation> held = container == null ? List.of() : container.powersOfType(ID);
        // Once a tick for the powers' conditions, and at once when a power is given or taken: Apoli makes a new list then.
        if (data.tick == player.tickCount && data.held == held) return data;
        data.tick = player.tickCount;
        data.held = held;
        if (held.isEmpty()) {
            if (!data.configs.isEmpty()) {
                data.configs.clear();
                data.shown = Set.of();
                data.hidden = Set.of();
            }
            return data;
        }
        Set<String> shown = new LinkedHashSet<>(2);
        Set<String> hidden = new LinkedHashSet<>(2);
        data.configs.clear();
        PowerLookup.forEachEntry(player, ID, Config.class, (id, cfg) -> {
            String key = id.toString();
            data.configs.put(key, cfg);
            (cfg.visible ? shown : hidden).add(key);
        });
        data.shown = shown;
        data.hidden = hidden;
        return data;
    }

    private static Set<String> ids(Player player, boolean visible) {
        if (COUNTING.get()) return Set.of();
        PerPlayer data = refresh(player);
        return visible ? data.shown : data.hidden;
    }

    /** The backpack item standing in for this power, made once and kept so the mod sees the same stack every time. */
    static ItemStack stack(Player player, String powerId) {
        PerPlayer data = refresh(player);
        Config cfg = data.configs.get(powerId);
        if (cfg == null) return ItemStack.EMPTY;
        Made made = data.stacks.get(powerId);
        if (made != null && made.config == cfg) return made.stack;
        if (made != null && made.config.tier.equals(cfg.tier)) {
            Packs.wrapper(made.stack).setColors(cfg.mainColor, cfg.accentColor);
            data.stacks.put(powerId, new Made(cfg, made.stack));
            STACKS.put(made.stack, cfg);
            return made.stack;
        }
        Item item = BuiltInRegistries.ITEM.get(BackpackConditions.tierItem(cfg.tier));
        ItemStack stack = new ItemStack(item);
        IBackpackWrapper wrapper = Packs.wrapper(stack);
        wrapper.setContentsUuid(contentsId(player.getUUID(), powerId));
        wrapper.setColors(cfg.mainColor, cfg.accentColor);
        data.stacks.put(powerId, new Made(cfg, stack));
        STACKS.put(stack, cfg);
        if (!player.level().isClientSide) giveUpgrades(player, powerId, cfg, wrapper);
        return stack;
    }

    static UUID contentsId(UUID player, String powerId) {
        return UUID.nameUUIDFromBytes(("aea:backpack/" + player + "/" + powerId).getBytes(StandardCharsets.UTF_8));
    }

    /** The config of a power backpack's stack, or null for a real backpack. */
    public static @Nullable Config configOf(ItemStack stack) {
        return STACKS.isEmpty() ? null : STACKS.get(stack);
    }

    private static void giveUpgrades(Player player, String powerId, Config cfg, IBackpackWrapper wrapper) {
        if (cfg.upgrades.isEmpty()) return;
        CompoundTag root = player.getPersistentData();
        CompoundTag data = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, data);
        ListTag given = data.getList(GIVEN, Tag.TAG_STRING);
        for (int i = 0; i < given.size(); i++) if (given.getString(i).equals(powerId)) return;
        UpgradeHandler upgrades = wrapper.getUpgradeHandler();
        for (Item item : cfg.upgrades) {
            ItemStack upgrade = new ItemStack(item);
            for (int slot = 0; slot < upgrades.getSlots() && !upgrade.isEmpty(); slot++) {
                if (upgrades.getStackInSlot(slot).isEmpty()) upgrade = upgrades.insertItem(slot, upgrade, false);
            }
        }
        given.add(StringTag.valueOf(powerId));
        data.put(GIVEN, given);
    }

    static void register() {
        PlayerInventoryProvider provider = PlayerInventoryProvider.get();
        provider.addPlayerInventoryHandler(HIDDEN, p -> ids(p, false), (p, id) -> COUNTING.get() ? 0 : 1,
            (p, id, slot) -> stack(p, id), false, false, false, true);
        provider.addPlayerInventoryHandler(SHOWN, p -> ids(p, true), (p, id) -> COUNTING.get() ? 0 : 1,
            (p, id, slot) -> stack(p, id), false, true, false, true);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, BackpackPower::tick);
        OpenBackpack.register();
    }

    private static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.isSpectator() || player.isDeadOrDying()) return;
        if (!PowerLookup.holdsType(player, ID)) return;
        PerPlayer data = refresh(player);
        tickAll(player, data.shown);
        tickAll(player, data.hidden);
    }

    private static void tickAll(Player player, Set<String> ids) {
        if (ids.isEmpty()) return;
        for (String id : ids) {
            ItemStack stack = stack(player, id);
            if (stack.isEmpty()) continue;
            List<ITickableUpgrade> upgrades = BackpackPowers.withoutDisabled(player,
                Packs.wrapper(stack).getUpgradeHandler().getWrappersThatImplement(ITickableUpgrade.class));
            for (int i = 0; i < upgrades.size(); i++) {
                ITickableUpgrade upgrade = upgrades.get(i);
                if (!player.level().isClientSide) upgrade.tick(player, player.level(), player.blockPosition());
                else if (player.isLocalPlayer()) upgrade.clientTick(player, player.level(), player.blockPosition());
            }
        }
    }
}
