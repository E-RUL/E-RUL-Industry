package com.erul.industry.early;

import com.erul.industry.AnomalyClient;
import net.minecraft.client.audio.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=SoundManager.class,remap=false)
abstract class MixinAnomalySound {
    @Inject(method="func_148594_a",at=@At("RETURN"),cancellable=true,require=1)
    private void erul$volume(ISound sound, SoundPoolEntry pool, SoundCategory category, CallbackInfoReturnable<Float> cir) {
        float gain=AnomalyClient.gain(sound,category);
        if (gain<1) cir.setReturnValue(cir.getReturnValue()*gain);
    }
}
