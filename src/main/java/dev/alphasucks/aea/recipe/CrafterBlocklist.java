package dev.alphasucks.aea.recipe;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.AEA;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Recipes the Crafter block can't make: {@code data/<namespace>/aea/crafter_blocklist/*.json}, each with a list of
 * {@code recipes}. An entry is a recipe id, and {@code *} in it stands for any text. Players can still craft them.
 */
public final class CrafterBlocklist extends SimpleJsonResourceReloadListener {
    private record File(List<String> recipes) {
        static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().fieldOf("recipes").forGetter(File::recipes)).apply(i, File::new));
    }

    private static volatile RecipeList blocked = RecipeList.EMPTY;

    public CrafterBlocklist() {
        super(new Gson(), "aea/crafter_blocklist");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<String> entries = new ArrayList<>();
        files.forEach((name, json) -> File.CODEC.parse(JsonOps.INSTANCE, json)
            .resultOrPartial(error -> AEA.LOGGER.warn("[AEA] Crafter blocklist {}: {}", name, error))
            .ifPresent(file -> entries.addAll(file.recipes)));
        blocked = RecipeList.of("Crafter blocklist", entries);
    }

    public static boolean blocks(ResourceLocation recipe) {
        return blocked.contains(recipe);
    }
}
