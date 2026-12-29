package com.erul.industry.mixin;

import com.erul.industry.JingweiNative;
import gregtech.api.logic.ProcessingLogic;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** CrossRecipeProcessingLogic resets its own pattern context without calling GT's selector. */
@Pseudo
@Mixin(targets = "com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic", remap = false)
public abstract class JingweiCross extends ProcessingLogic {
    @Inject(method = "tryCachePossibleRecipesFromPattern", at = @At("RETURN"), cancellable = true)
    private void erul$crossOrder(IDualInputInventoryWithPattern inventory, CallbackInfoReturnable<Boolean> cir) {
        if (!(inventory instanceof JingweiNative) || !cir.getReturnValueZ()) return;
        if (((JingweiNative) inventory).prepare(getCurrentRecipeMap())) activeDualInv = inventory;
        else cir.setReturnValue(false);
    }
}
