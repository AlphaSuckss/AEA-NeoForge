package dev.alphasucks.aea.recipe;

import dev.alphasucks.aea.AEA;
import dev.overgrown.apoli.recipe.ApoliPowerRecipes;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** The {@code recipes} of a data file: recipe ids, where {@code *} stands for any text. */
record RecipeList(Set<ResourceLocation> ids, List<Pattern> patterns) {
    static final RecipeList EMPTY = new RecipeList(Set.of(), List.of());

    /** @param source what the entries come from, for the log */
    static RecipeList of(String source, List<String> entries) {
        Set<ResourceLocation> ids = new HashSet<>();
        List<Pattern> patterns = new ArrayList<>();
        for (String entry : entries) {
            if (entry.indexOf('*') >= 0) {
                String full = entry.indexOf(':') < 0 ? "minecraft:" + entry : entry;
                patterns.add(Pattern.compile("\\Q" + full.replace("*", "\\E.*\\Q") + "\\E"));
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(entry);
            if (id == null) AEA.LOGGER.warn("[AEA] {}: \"{}\" is not a recipe id", source, entry);
            else ids.add(id);
        }
        return new RecipeList(ids, patterns);
    }

    /** A recipe from an {@code apoli:recipe} power can be registered under another id, so its own id counts too. */
    boolean contains(ResourceLocation recipe) {
        if (ids.isEmpty() && patterns.isEmpty()) return false;
        ResourceLocation declared = ApoliPowerRecipes.declaredId(recipe);
        return listed(recipe) || declared != null && !declared.equals(recipe) && listed(declared);
    }

    private boolean listed(ResourceLocation id) {
        if (ids.contains(id)) return true;
        if (patterns.isEmpty()) return false;
        String text = id.toString();
        for (Pattern pattern : patterns) if (pattern.matcher(text).matches()) return true;
        return false;
    }
}
