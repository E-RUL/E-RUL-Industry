package com.erul.industry.mixin;

import com.erul.industry.JingweiNative;
import gregtech.api.recipe.RecipeMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase", remap = false)
public abstract class JingweiCrossHost implements JingweiNative.Cross {
    @Shadow abstract void setProcessingRecipeMap(RecipeMap<?> map);
    @Override public void erul$processingMap(RecipeMap<?> map) { setProcessingRecipeMap(map); }
}
