package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.recipe.CrafterBlocklist;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.CrafterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** Blocklisted recipes find no match in a Crafter. Its screen asks the same method, so it shows no result either. */
@Mixin(CrafterBlock.class)
public abstract class CrafterBlockMixin {
    @ModifyReturnValue(method = "getPotentialResults", at = @At("RETURN"))
    private static Optional<RecipeHolder<CraftingRecipe>> aea$skipBlocked(Optional<RecipeHolder<CraftingRecipe>> found) {
        return found.isPresent() && CrafterBlocklist.blocks(found.get().id()) ? Optional.empty() : found;
    }
}
