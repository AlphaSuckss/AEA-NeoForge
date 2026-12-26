package dev.alphasucks.aea.recipe;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.AEA;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.recipe.ApoliPowerRecipes;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Leaves crafting recipes a player can't use out of the recipe list the server sends them, so recipe viewers don't show
 * them: those of {@code apoli:recipe} powers the player doesn't have, and the {@code recipes} in
 * {@code data/<namespace>/aea/recipe_visibility/*.json} while the player doesn't have the file's {@code power}.
 * The server still knows every recipe, so what can be crafted doesn't change.
 *
 * <p>Only crafting recipes: the server alone works out what a crafting grid makes, while a stonecutter's buttons are
 * numbered by the client's own list.
 */
public final class RecipeVisibility extends SimpleJsonResourceReloadListener {
    private record File(List<String> recipes, ResourceLocation power) {
        static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().fieldOf("recipes").forGetter(File::recipes),
            ResourceLocation.CODEC.fieldOf("power").forGetter(File::power)).apply(i, File::new));
    }

    private record Rule(RecipeList recipes, ResourceLocation power) {}

    /** What a player was last sent. */
    private record Sent(Set<ResourceLocation> powers, Set<ResourceLocation> hidden, int tick) {}

    private static final ResourceLocation RECIPE_POWER = ResourceLocation.fromNamespaceAndPath("apoli", "recipe");
    private static final int CHECK_INTERVAL = 10;
    /** REI ignores a recipe list that comes within a second of the last one, so leave more than that between two. */
    private static final int RESEND_INTERVAL = 60;

    private static volatile List<Rule> rules = List.of();
    private static final Map<ResourceLocation, List<ResourceLocation>> POWERS_BY_RECIPE = new ConcurrentHashMap<>();
    private static final Map<ServerGamePacketListenerImpl, Sent> SENT = Collections.synchronizedMap(new WeakHashMap<>());

    private RecipeVisibility() {
        super(new Gson(), "aea/recipe_visibility");
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new RecipeVisibility()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Rule> read = new ArrayList<>();
        files.forEach((name, json) -> File.CODEC.parse(JsonOps.INSTANCE, json)
            .resultOrPartial(error -> AEA.LOGGER.warn("[AEA] Recipe visibility {}: {}", name, error))
            .ifPresent(file -> read.add(new Rule(RecipeList.of("Recipe visibility " + name, file.recipes), file.power))));
        rules = List.copyOf(read);
        POWERS_BY_RECIPE.clear();
    }

    /** The recipe list as this player should get it. */
    public static ClientboundUpdateRecipesPacket filter(ServerGamePacketListenerImpl connection, ClientboundUpdateRecipesPacket packet) {
        ServerPlayer player = connection.player;
        Set<ResourceLocation> hidden = hidden(player, packet.getRecipes());
        SENT.put(connection, new Sent(activePowers(player), hidden, player.server.getTickCount()));
        if (hidden.isEmpty()) return packet;
        List<RecipeHolder<?>> shown = new ArrayList<>(packet.getRecipes().size() - hidden.size());
        for (RecipeHolder<?> recipe : packet.getRecipes()) if (!hidden.contains(recipe.id())) shown.add(recipe);
        return new ClientboundUpdateRecipesPacket(shown);
    }

    private static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (now % CHECK_INTERVAL != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Sent sent = SENT.get(player.connection);
            if (sent == null || now - sent.tick < RESEND_INTERVAL) continue;
            Set<ResourceLocation> powers = activePowers(player);
            if (powers.equals(sent.powers)) continue;
            Collection<RecipeHolder<?>> recipes = server.getRecipeManager().getOrderedRecipes();
            if (hidden(player, recipes).equals(sent.hidden)) {
                SENT.put(player.connection, new Sent(powers, sent.hidden, sent.tick));
                continue;
            }
            player.connection.send(new ClientboundUpdateRecipesPacket(recipes));
            // The client's recipe book skipped the unlocked recipes it didn't know.
            player.getRecipeBook().sendInitialRecipeBook(player);
        }
    }

    private static Set<ResourceLocation> hidden(ServerPlayer player, Collection<RecipeHolder<?>> recipes) {
        PowerContainer container = PowerContainer.of(player);
        Set<ResourceLocation> hidden = new HashSet<>();
        for (RecipeHolder<?> recipe : recipes) {
            if (recipe.value().getType() != RecipeType.CRAFTING) continue;
            if (!ApoliPowerRecipes.canCraft(player, recipe.id()) || !listedFor(container, recipe.id())) hidden.add(recipe.id());
        }
        return hidden;
    }

    /** A recipe in several files shows for the power of any of them. */
    private static boolean listedFor(PowerContainer container, ResourceLocation recipe) {
        if (rules.isEmpty()) return true;
        List<ResourceLocation> powers = POWERS_BY_RECIPE.computeIfAbsent(recipe,
            id -> rules.stream().filter(rule -> rule.recipes.contains(id)).map(Rule::power).toList());
        if (powers.isEmpty()) return true;
        for (ResourceLocation power : powers) if (isActive(container, power)) return true;
        return false;
    }

    /** The powers the player has that decide what they see. */
    private static Set<ResourceLocation> activePowers(ServerPlayer player) {
        PowerContainer container = PowerContainer.of(player);
        if (container == null) return Set.of();
        Set<ResourceLocation> active = new HashSet<>();
        for (ResourceLocation power : container.powersOfType(RECIPE_POWER)) if (isActive(container, power)) active.add(power);
        for (Rule rule : rules) if (isActive(container, rule.power)) active.add(rule.power);
        return active;
    }

    private static boolean isActive(PowerContainer container, ResourceLocation power) {
        return container != null && container.hasPower(power) && !container.isSuppressed(power);
    }
}
