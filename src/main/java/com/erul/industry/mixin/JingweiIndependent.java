package com.erul.industry.mixin;

import com.erul.industry.JingweiNative;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** GTNL owns a second cache loop and never calls ProcessingLogic.process(). */
@Pseudo
@Mixin(targets = "com.science.gtnl.utils.recipes.GTNLProcessingLogic", remap = false)
public abstract class JingweiIndependent extends ProcessingLogic implements JingweiNative.Independent {
    @Inject(method = "tryCachePossibleRecipesFromPattern", at = @At("HEAD"), cancellable = true)
    private void erul$selectIndependent(IDualInputInventoryWithPattern inventory, CallbackInfoReturnable<Boolean> cir) {
        if (!(inventory instanceof JingweiNative)) return;
        activeDualInv = null;
        if (this instanceof JingweiNative.Processor && ((JingweiNative)inventory).prepare(machine, getCurrentRecipeMap()))
            activeDualInv = inventory;
        cir.setReturnValue(activeDualInv == inventory);
    }

    @WrapMethod(method = "process")
    private CheckRecipeResult erul$processIndependent(Operation<CheckRecipeResult> original) {
        if (!(activeDualInv instanceof JingweiNative)) return original.call();
        return ((JingweiNative.Processor)this).erul$processBound(original);
    }

    @Inject(method = "process", at = @At(value = "FIELD", target =
        "Lcom/science/gtnl/utils/recipes/GTNLProcessingLogic;isRecipeLocked:Z"), cancellable = true)
    private void erul$stopIndependentFallback(CallbackInfoReturnable<CheckRecipeResult> cir) {
        if (this instanceof JingweiNative.Processor && ((JingweiNative.Processor)this).erul$bound())
            cir.setReturnValue(CheckRecipeResultRegistry.NO_RECIPE);
    }
}
