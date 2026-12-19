package dev.alphasucks.aea.compat.legacy;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.overgrown.apoli.entity.disguise.DisguiseData;
import dev.overgrown.apoli.entity.disguise.DisguiseManager;
import dev.overgrown.apoli.power.builtin.CreativeFlightPower;
import dev.overgrown.apoli.scale.ScaleEasing;
import dev.overgrown.apoli.scale.ScaleType;
import dev.overgrown.apoli.scale.ScaleTypes;
import dev.overgrown.apoli.scale.Scales;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.CompoundTagArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Identity's and Walkers' shape commands ({@code walkers switchShape @s minecraft:bat}, {@code identity equip @s minecraft:bat}),
 * for packs made with those mods, played on Overgrown's disguises when the mods aren't installed. The player looks like the shape,
 * takes its hitbox and flies if it is in {@code #aea:flying_shapes}. Like both mods, the shape stays through relogs and deaths.
 */
public final class LegacyShapes {
    private LegacyShapes() {}

    private static final String KEY = "aea_shape";
    public static final TagKey<EntityType<?>> FLYING = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("aea", "flying_shapes"));
    private static final List<ScaleType> SIZE = List.of(ScaleTypes.HITBOX_WIDTH, ScaleTypes.HITBOX_HEIGHT, ScaleTypes.EYE_HEIGHT);
    private static final SuggestionProvider<CommandSourceStack> SHAPES = (c, b) -> SharedSuggestionProvider.suggestResource(
        BuiltInRegistries.ENTITY_TYPE.stream().filter(t -> t != EntityType.PLAYER && t.canSummon()).map(EntityType::getKey), b);
    private static boolean listening;

    public static void register(CommandDispatcher<CommandSourceStack> d, boolean walkers, boolean identity) {
        listen();
        if (walkers) {
            d.register(literal("walkers").requires(s -> s.hasPermission(2))
                .then(literal("switchShape").then(argument("players", EntityArgument.players())
                    .then(literal("normal").executes(c -> run(c, null, null)))
                    .then(argument("shape", ResourceLocationArgument.id()).suggests(SHAPES)
                        .executes(c -> run(c, ResourceLocationArgument.getId(c, "shape"), null))
                        .then(argument("nbt", CompoundTagArgument.compoundTag())
                            .executes(c -> run(c, ResourceLocationArgument.getId(c, "shape"), CompoundTagArgument.getCompoundTag(c, "nbt"))))))));
        }
        if (identity) {
            d.register(literal("identity").requires(s -> s.hasPermission(2))
                .then(literal("equip").then(argument("players", EntityArgument.players())
                    .then(argument("shape", ResourceLocationArgument.id()).suggests(SHAPES)
                        .executes(c -> run(c, ResourceLocationArgument.getId(c, "shape"), null))
                        .then(argument("nbt", CompoundTagArgument.compoundTag())
                            .executes(c -> run(c, ResourceLocationArgument.getId(c, "shape"), CompoundTagArgument.getCompoundTag(c, "nbt")))))))
                .then(literal("unequip").then(argument("players", EntityArgument.players()).executes(c -> run(c, null, null))))
                // Unlocking shapes has no meaning without Identity's menu: accepted so packs that call it don't fail.
                .then(literal("grant").then(argument("players", EntityArgument.players())
                    .then(argument("shape", ResourceLocationArgument.id()).suggests(SHAPES).executes(c -> EntityArgument.getPlayers(c, "players").size()))))
                .then(literal("revoke").then(argument("players", EntityArgument.players())
                    .then(argument("shape", ResourceLocationArgument.id()).suggests(SHAPES).executes(c -> EntityArgument.getPlayers(c, "players").size())))));
        }
    }

    private static int run(CommandContext<CommandSourceStack> c, @Nullable ResourceLocation shape, @Nullable CompoundTag nbt) throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(c, "players");
        if (shape != null && type(shape) == null) {
            c.getSource().sendFailure(Component.literal("Unknown shape: " + shape));
            return 0;
        }
        for (ServerPlayer p : players) set(p, shape, nbt);
        int n = players.size();
        c.getSource().sendSuccess(() -> Component.literal((shape == null ? "Returned " + n + " player(s) to normal" : "Changed " + n + " player(s) into " + shape)), true);
        return n;
    }

    @Nullable
    private static EntityType<?> type(ResourceLocation id) {
        EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        return t == EntityType.PLAYER ? null : t;
    }

    /** Changes the player into {@code shape}, or back to normal when it is null. */
    public static void set(ServerPlayer p, @Nullable ResourceLocation shape, @Nullable CompoundTag nbt) {
        if (shape == null) {
            if (!p.getPersistentData().contains(KEY)) return;
            p.getPersistentData().remove(KEY);
            DisguiseManager.remove(p);
            size(p, null);
            fly(p);
            return;
        }
        CompoundTag s = new CompoundTag();
        s.putString("id", shape.toString());
        if (nbt != null) s.put("nbt", nbt.copy());
        p.getPersistentData().put(KEY, s);
        apply(p);
    }

    @Nullable
    public static ResourceLocation shape(Player p) {
        if (!p.getPersistentData().contains(KEY)) return null;
        return ResourceLocation.tryParse(p.getPersistentData().getCompound(KEY).getString("id"));
    }

    private static void apply(ServerPlayer p) {
        ResourceLocation id = shape(p);
        EntityType<?> type = id == null ? null : type(id);
        if (type == null) {
            set(p, null, null);
            return;
        }
        CompoundTag s = p.getPersistentData().getCompound(KEY);
        Optional<CompoundTag> nbt = s.contains("nbt") ? Optional.of(s.getCompound("nbt").copy()) : Optional.empty();
        // An empty name keeps the player's own name over the shape, as Identity and Walkers did.
        DisguiseManager.apply(p, new DisguiseData(id, Optional.empty(), nbt, Optional.of("")), true);
        size(p, type);
        fly(p);
    }

    /** The shape's hitbox and eye height, through Apoli's scales so the client agrees. */
    private static void size(ServerPlayer p, @Nullable EntityType<?> type) {
        EntityDimensions me = EntityType.PLAYER.getDimensions();
        if (type == null) {
            for (ScaleType t : SIZE) if (Scales.base(p, t) != 1f) Scales.set(p, t, 1f, 0, ScaleEasing.LINEAR);
            return;
        }
        EntityDimensions d = type.getDimensions();
        Scales.set(p, ScaleTypes.HITBOX_WIDTH, d.width() / me.width(), 0, ScaleEasing.LINEAR);
        Scales.set(p, ScaleTypes.HITBOX_HEIGHT, d.height() / me.height(), 0, ScaleEasing.LINEAR);
        Scales.set(p, ScaleTypes.EYE_HEIGHT, d.eyeHeight() / me.eyeHeight(), 0, ScaleEasing.LINEAR);
    }

    /** Whether the player's shape gives it flight. On the client, read from the disguise the server sent. */
    public static boolean flies(Player p) {
        if (p.level().isClientSide()) return LegacyShapesClient.flies(p);
        ResourceLocation id = shape(p);
        EntityType<?> type = id == null ? null : type(id);
        return type != null && type.is(FLYING);
    }

    private static void fly(ServerPlayer p) {
        Abilities a = p.getAbilities();
        if (flies(p)) {
            if (!a.mayfly) {
                a.mayfly = true;
                p.onUpdateAbilities();
            }
            p.getPersistentData().putBoolean(KEY + "_flight", true);
        } else if (p.getPersistentData().getBoolean(KEY + "_flight")) {
            p.getPersistentData().remove(KEY + "_flight");
            if (a.mayfly && !a.instabuild && !p.isSpectator() && !CreativeFlightPower.providesFlight(p)) {
                a.mayfly = false;
                a.flying = false;
                p.onUpdateAbilities();
            }
        }
    }

    private static void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> again(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> again(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> again(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.Clone.class, e -> {
            CompoundTag old = e.getOriginal().getPersistentData();
            for (String k : List.of(KEY, KEY + "_flight")) {
                if (old.contains(k)) e.getEntity().getPersistentData().put(k, old.get(k).copy());
            }
        });
        // Game mode changes and other flight powers can take flight away; a flying shape keeps it.
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 5 == 0 && p.getPersistentData().contains(KEY)) fly(p);
        });
    }

    private static void again(Player p) {
        if (p instanceof ServerPlayer sp && sp.getPersistentData().contains(KEY)) apply(sp);
    }
}
