package com.erul.industry.early;

import com.erul.industry.AnomalyClient;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The sky pass precedes terrain. There is no world-space body or HUD projection. */
@Mixin(value=RenderGlobal.class,remap=false)
abstract class MixinAnomalySky {
    @Inject(method="func_72714_a(F)V",at=@At("RETURN"),require=1)
    private void erul$sky(float partial,CallbackInfo ci) { AnomalyClient.sky(partial); }
}
