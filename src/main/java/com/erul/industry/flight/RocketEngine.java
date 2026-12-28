package com.erul.industry.flight;

import com.erul.industry.WildfireFlight;
import gregtech.api.util.GTRecipe;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.MTELargeRocketEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = MTELargeRocketEngine.class, remap = false)
abstract class RocketEngine {
    // After F-1A scales the tank by 0.9 or 0.3, the same billable amount drives energy and drain.
    @ModifyVariable(method = "consumeFuel", at = @At("STORE"), index = 2, require = 1)
    private int erul$limitBatch(int amount, GTRecipe recipe, int tankAmount) {
        if (recipe.mFluidInputs == null || recipe.mFluidInputs.length == 0
                || !WildfireFlight.isLiquidFuel(recipe.mFluidInputs[0])) return amount;
        return Math.min(amount, Integer.MAX_VALUE / 3 / recipe.mSpecialValue);
    }
}
