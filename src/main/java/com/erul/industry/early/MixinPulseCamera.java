package com.erul.industry.early;

import com.erul.industry.PulseRenderer;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Same matrix scope as hurt-camera and view bob. Vanilla rebuilds it for every world pass. */
@Mixin(value=EntityRenderer.class,remap=false)
abstract class MixinPulseCamera {
    @Inject(method="func_78467_g(F)V",at=@At("HEAD"),require=1)
    private void erul$pulseCamera(float partial,CallbackInfo ci){
        PulseRenderer.camera(partial);
    }
}
