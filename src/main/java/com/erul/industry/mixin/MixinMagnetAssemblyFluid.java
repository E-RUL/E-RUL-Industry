package com.erul.industry.mixin;

import com.erul.industry.MagnetGenerator;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.common.tileentities.machines.MTEHatchInputME;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** GTNR's fluid side returns an extracted volume instead of the AE stack. */
@Pseudo
@Mixin(targets = "com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch", remap = false)
abstract class MixinMagnetAssemblyFluid {
    @ModifyExpressionValue(method = "endRecipeProcessing", at = @At(value = "INVOKE", target =
        "Lcom/xyp/gtneverreset/common/machine/hatch/SuperAdvancedMEInputHatch;extractFluid("
            + "Lappeng/api/storage/IMEMonitor;Lappeng/api/networking/energy/IEnergyGrid;"
            + "Lnet/minecraftforge/fluids/FluidStack;JZ)J"))
    private long erul$magnetVolume(long paid, @Local(argsOnly = true) MTEMultiBlockBase controller,
            @Local MTEHatchInputME.Slot slot) {
        if (controller instanceof MagnetGenerator && paid > 0) {
            ((MagnetGenerator) controller).confirmMEFluid(slot.config.getFluid(), paid);
        }
        return paid;
    }
}
