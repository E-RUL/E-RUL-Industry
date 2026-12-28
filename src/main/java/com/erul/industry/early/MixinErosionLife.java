package com.erul.industry.early;

import com.erul.industry.ErosionDeath;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=EntityLivingBase.class,remap=false,priority=1500)
abstract class MixinErosionLife implements ErosionDeath.Life {
    @Unique private int erul$phase;
    @Override public int erul$erosionPhase(){return erul$phase;}
    @Override public void erul$erosionPhase(int phase){erul$phase=phase;}

    @Inject(method="func_110143_aJ()F",at=@At("HEAD"),cancellable=true,require=1)
    private void erul$terminalHealth(CallbackInfoReturnable<Float> result){
        if(erul$phase>=ErosionDeath.SETTLING)result.setReturnValue(0f);
    }
    @Inject(method="func_70606_j(F)V",at=@At("HEAD"),cancellable=true,require=1)
    private void erul$preventRevival(float health,CallbackInfo call){
        if(erul$phase==ErosionDeath.NORMAL)return;
        // During the show a direct health write must not preempt the countdown.
        // Once admitted, the watcher is already zero and revival writes must be ignored.
        if(erul$phase>=ErosionDeath.SETTLING || !(health>0))call.cancel();
    }
}
