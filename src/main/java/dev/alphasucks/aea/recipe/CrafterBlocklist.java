package dev.alphasucks.aea.recipe;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.AEA;
import dev.overgrown.apoli.recipe.ApoliPowerRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Recipes the Crafter block can't make: {@code data/<namespace>/aea/crafter_blocklist/*.json}, each with a list of
 * {@code recipes}. An entry is a recipe id, and {@code *} in it stands for any text. Players can still craft them.
 */
public final class CrafterBlocklist extends SimpleJsonResourceReloadListener {
    private record File(List<String> recipes) {
        static final Codec<File> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().fieldOf("recipes").forGetter(File::recipes)).apply(i, File::new));
    }

    private static volatile Set<ResourceLocation> ids = Set.of();
    private static volatile List<Pattern> patterns = List.of();

    public CrafterBlocklist() {
        super(new Gson(), "aea/crafter_blocklist");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Set<ResourceLocation> exact = new HashSet<>();
        List<Pattern> wild = new ArrayList<>();
        files.forEach((name, json) -> File.CODEC.parse(JsonOps.INSTANCE, json)
            .resultOrPartial(error -> AEA.LOGGER.warn("[AEA] Crafter blocklist {}: {}", name, error))
            .ifPresent(file -> {
                for (String entry : file.recipes) {
                    if (entry.indexOf('*') >= 0) {
                        String full = entry.indexOf(':') < 0 ? "minecraft:" + entry : entry;
                        wild.add(Pattern.compile("\\Q" + full.replace("*", "\\E.*\\Q") + "\\E"));
                        continue;
                    }
                    ResourceLocation id = ResourceLocation.tryParse(entry);
                    if (id == null) AEA.LOGGER.warn("[AEA] Crafter blocklist {}: \"{}\" is not a recipe id", name, entry);
                    else exact.add(id);
                }
            }));
        ids = exact;
        patterns = wild;
    }

    /** A recipe from an {@code apoli:recipe} power can be registered under another id, so its own id counts too. */
    public static boolean blocks(ResourceLocation recipe) {
        if (ids.isEmpty() && patterns.isEmpty()) return false;
        ResourceLocation declared = ApoliPowerRecipes.declaredId(recipe);
        return listed(recipe) || declared != null && !declared.equals(recipe) && listed(declared);
    }

    private static boolean listed(ResourceLocation id) {
        if (ids.contains(id)) return true;
        String text = id.toString();
        for (Pattern pattern : patterns) if (pattern.matcher(text).matches()) return true;
        return false;
    }
}
