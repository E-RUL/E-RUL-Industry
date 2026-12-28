package com.erul.industry.flight;

import com.erul.industry.WildfireFlight;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.common.tileentities.machines.multi.MTEUniversalChemicalFuelEngine;
import java.util.ArrayList;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = MTEUniversalChemicalFuelEngine.class, remap = false)
abstract class ChemicalEngine {
    // Only skip the diesel alias. UCFE will price and consume the fluid in its normal rocket pass.
    @Redirect(method = "processFuel", require = 1, at = @At(value = "INVOKE",
        target = "Lgregtech/common/tileentities/machines/multi/MTEUniversalChemicalFuelEngine;findFuel(Lgregtech/api/util/GTRecipe;)Lnet/minecraftforge/fluids/FluidStack;"))
    private FluidStack erul$selectFuel(MTEUniversalChemicalFuelEngine engine, GTRecipe recipe,
            ArrayList<FluidStack> inputs, RecipeMap<?> map, long promoter, double coefficient, double multiplier) {
        FluidStack fuel = engine.findFuel(recipe);
        return map == RecipeMaps.dieselFuels && WildfireFlight.isCrude(fuel) ? null : fuel;
    }
}
