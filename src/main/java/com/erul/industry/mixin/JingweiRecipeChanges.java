package com.erul.industry.mixin;

import com.erul.industry.Jingwei;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.util.GTRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Invalidate even a negative match when a pack script replaces recipes in place. */
@Mixin(value = RecipeMapBackend.class, remap = false)
public abstract class JingweiRecipeChanges {
    @Inject(method = {"removeRecipe", "removeRecipes", "clearRecipes", "reInit"}, at = @At("RETURN"))
    private void erul$recipesRemoved(CallbackInfo ci) { Jingwei.recipesChanged(); }

    @Inject(method = "compileRecipe", at = @At("RETURN"))
    private void erul$recipeAdded(CallbackInfoReturnable<GTRecipe> cir) { Jingwei.recipesChanged(); }
}
