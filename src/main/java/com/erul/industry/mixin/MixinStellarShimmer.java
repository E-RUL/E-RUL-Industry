package com.erul.industry.mixin;

import com.erul.industry.IndustryMetals;
import gregtech.api.recipe.RecipeMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GTNL registers the real conversion separately from its NEI recipes. */
@Pseudo
@Mixin(targets = "com.science.gtnl.common.recipe.gtnl.ShimmerRecipes", remap = false)
abstract class MixinStellarShimmer {
    @Inject(method = "registerConversion", at = @At("HEAD"), cancellable = true)
    private static void erul$excludeStellar(ItemStack input, ObjectList<ItemStack> outputs, CallbackInfo ci) {
        if (IndustryMetals.isStellar(input)) {
            ci.cancel();
            return;
        }
        if (outputs == null) return;
        for (ItemStack item : outputs) {
            if (IndustryMetals.isStellar(item)) {
                ci.cancel();
                return;
            }
        }
    }

    @Inject(method = "loadRecipes", at = @At("RETURN"))
    private static void erul$alignStellarDisplay(CallbackInfo ci) {
        IndustryMetals.removeStellarDisassembly(RecipeMap.ALL_RECIPE_MAPS.get("gtnl.recipe.shimmer"));
    }
}
