package com.erul.industry.mixin;

import com.erul.industry.JingweiNative;
import gregtech.api.interfaces.tileentity.IVoidable;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.objects.GTDualInputPattern;
import gregtech.api.util.GTRecipe;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some custom GTNL builders omit both input setters. Supply only the verified
 * private working copy, before native parallel, void-protection and consumption checks. */
@Pseudo
@Mixin(targets = "com.science.gtnl.utils.recipes.GTNLParallelHelper", remap = false)
public abstract class JingweiParallel {
    @Shadow public IVoidable machine;
    @Shadow public GTRecipe recipe;
    @Shadow public ItemStack[] itemInputs;
    @Shadow public FluidStack[] fluidInputs;

    @Inject(method = "determineParallel", at = @At("HEAD"))
    private void erul$missingWorkingCopy(CallbackInfo ci) {
        if (itemInputs != null || fluidInputs != null || !(machine instanceof JingweiNative.Host)) return;
        ProcessingLogic logic = ((JingweiNative.Host)machine).erul$logic();
        if (!(logic instanceof JingweiNative.Processor)) return;
        GTDualInputPattern view = ((JingweiNative.Processor)logic).erul$inputs(recipe);
        if (view == null) return;
        itemInputs = view.inputItems;
        fluidInputs = view.inputFluid;
    }
}
