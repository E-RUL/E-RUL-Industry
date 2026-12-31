package com.erul.industry.mixin;

import com.erul.industry.FactoryPort;
import com.erul.industry.JingweiNative;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gregtech.api.logic.ProcessingLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** GTNR 0.1.71 checks power and thread capacity after process() but before committing inputs. */
@Pseudo
@Mixin(targets = "com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic", remap = false)
public abstract class JingweiThreads extends ProcessingLogic implements JingweiNative.Deferred {
    @Shadow private boolean preparing;
    @Unique private FactoryPort.Order erul$jingweiOrder;
    @Unique private int erul$jingweiCount;

    // Keep the scoped inventory until the GT hook verifies the machine's own lock.
    @ModifyExpressionValue(method = "processRecipe", at = @At(value = "FIELD", target =
        "Lcom/xyp/gtneverreset/common/machine/multiMachineBase/processing/RecipeThreadProcessingLogic;isRecipeLocked:Z"))
    private boolean erul$keepJingweiInventory(boolean locked) {
        return locked && !(activeDualInv instanceof JingweiNative);
    }

    @Override public boolean erul$stageJingwei(FactoryPort.Order order, int count) {
        if (!preparing) return order.claim(count);
        erul$jingweiOrder = order;
        erul$jingweiCount = count;
        return true;
    }

    @Inject(method = "canCommitInputs", at = @At("RETURN"), cancellable = true)
    private void erul$checkOrder(CallbackInfoReturnable<Boolean> cir) {
        if (erul$jingweiOrder != null && cir.getReturnValueZ()
                && erul$jingweiOrder.available(erul$jingweiCount) != erul$jingweiCount) cir.setReturnValue(false);
    }

    // 0.1.78 reads itemCopies twice. Debit once, after canCommitInputs and before writes.
    @Inject(method = "commitInputs", at = @At(value = "FIELD", ordinal = 0, target =
        "Lcom/xyp/gtneverreset/common/machine/multiMachineBase/processing/RecipeThreadProcessingLogic;itemCopies:Ljava/util/Map;"),
        cancellable = true)
    private void erul$commitOrder(CallbackInfoReturnable<Boolean> cir) {
        if (erul$jingweiOrder != null && !erul$jingweiOrder.claim(erul$jingweiCount)) cir.setReturnValue(false);
    }

    @Inject(method = "discardInputs", at = @At("HEAD"))
    private void erul$forgetOrder(CallbackInfo ci) {
        erul$jingweiOrder = null;
        erul$jingweiCount = 0;
    }
}
