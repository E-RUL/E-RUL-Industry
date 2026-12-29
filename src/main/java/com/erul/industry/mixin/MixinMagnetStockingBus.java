package com.erul.industry.mixin;

import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEStack;
import com.erul.industry.MagnetGenerator;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** GT reports a failed batch even if AE returned part of the order. Observe the receipt before GT drops it. */
@Pseudo
@Mixin(targets = {
    "gregtech.common.tileentities.machines.MTEHatchInputBusME",
    "gregtech.common.tileentities.machines.MTEHatchInputME",
    "com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus"
}, remap = false)
abstract class MixinMagnetStockingBus {
    @ModifyExpressionValue(method = "endRecipeProcessing", at = @At(value = "INVOKE", target =
        "Lappeng/util/Platform;poweredExtraction(Lappeng/api/networking/energy/IEnergySource;"
            + "Lappeng/api/storage/IMEInventory;Lappeng/api/storage/data/IAEStack;"
            + "Lappeng/api/networking/security/BaseActionSource;)Lappeng/api/storage/data/IAEStack;"))
    private IAEStack<?> erul$magnetReceipt(IAEStack<?> received, @Local(argsOnly = true) MTEMultiBlockBase controller) {
        if (controller instanceof MagnetGenerator && received instanceof IAEItemStack) {
            ((MagnetGenerator) controller).confirmMEItem(((IAEItemStack) received).getItemStack());
        } else if (controller instanceof MagnetGenerator && received instanceof IAEFluidStack) {
            ((MagnetGenerator) controller).confirmMEFluid(((IAEFluidStack) received).getFluid(), received.getStackSize());
        }
        return received;
    }
}
