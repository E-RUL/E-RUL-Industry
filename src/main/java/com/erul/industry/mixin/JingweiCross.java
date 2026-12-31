package com.erul.industry.mixin;

import com.erul.industry.JingweiNative;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import org.spongepowered.asm.mixin.Shadow;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** CrossRecipeProcessingLogic resets its own pattern context without calling GT's selector. */
@Pseudo
@Mixin(targets = "com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic", remap = false)
public abstract class JingweiCross extends ProcessingLogic implements JingweiNative.CrossProcessor {
    @Shadow private RecipeMap<?> patternRecipeMap;
    @Inject(method = "tryCachePossibleRecipesFromPattern", at = @At("RETURN"), cancellable = true)
    private void erul$crossOrder(IDualInputInventoryWithPattern inventory, CallbackInfoReturnable<Boolean> cir) {
        if (!(inventory instanceof JingweiNative) || !cir.getReturnValueZ()) return;
        JingweiNative order = (JingweiNative)inventory;
        if (!(machine instanceof JingweiNative.Cross) || !order.prepare(machine, getCurrentRecipeMap())) {
            cir.setReturnValue(false);
            return;
        }
        // Equivalent to the verified RecipeMapPatternInventory map, without making
        // the generic inventory implement a hard dependency on an optional mod.
        patternRecipeMap = order.map();
        activeDualInv = inventory;
    }

    @Inject(method = "processRecipe", at = @At("HEAD"))
    private void erul$setControllerTable(CallbackInfoReturnable<CheckRecipeResult> cir) {
        // CrossRecipeProcessingLogic clears both fields in its own finally block.
        if (activeDualInv instanceof JingweiNative && machine instanceof JingweiNative.Cross)
            ((JingweiNative.Cross)machine).erul$processingMap(patternRecipeMap);
    }
}
