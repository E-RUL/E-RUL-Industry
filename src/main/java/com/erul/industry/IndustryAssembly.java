package com.erul.industry;

import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.recipe.Scanning;
import gtPlusPlus.core.material.MaterialMisc;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import tectech.recipe.TTRecipeAdder;

final class IndustryAssembly {
    static ItemStack metal(String form, int amount) {
        ItemStack stack = GTOreDictUnificator.get(form, amount);
        if (stack == null) throw new IllegalStateException("Missing material " + form);
        return stack;
    }

    static FluidStack solder(int litres) {
        return MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(litres);
    }

    static void line(ItemStack out, ItemStack sample, long voltage, int ticks, int cps, int seconds,
                     FluidStack[] fluids, ItemStack... in) {
        NeuralCircuits.validate(in, fluids, false);
        int index = RecipeAssemblyLine.sAssemblylineRecipes.size();
        int eu = Math.toIntExact(voltage);
        if (!TTRecipeAdder.addResearchableAssemblylineRecipe(sample, cps * seconds, cps, eu, 1,
                in, fluids, out, ticks, eu)) {
            throw new IllegalStateException("Failed research for " + out);
        }
        sync(index, out);
    }

    static void scannedLine(ItemStack out, ItemStack sample, long voltage, int ticks, Scanning scan,
                            FluidStack[] fluids, ItemStack... in) {
        NeuralCircuits.validate(in, fluids, false);
        int index = RecipeAssemblyLine.sAssemblylineRecipes.size();
        EdenRecipes.recipe(in).metadata(GTRecipeConstants.RESEARCH_ITEM, sample)
            .metadata(GTRecipeConstants.SCANNING, scan).fluidInputs(fluids).itemOutputs(out)
            .duration(ticks).eut(voltage).addTo(GTRecipeConstants.AssemblyLine);
        sync(index, out);
    }

    private static void sync(int index, ItemStack out) {
        if (RecipeAssemblyLine.sAssemblylineRecipes.size() != index + 1) {
            throw new IllegalStateException("Missing assembly line recipe for " + out);
        }
        UivComponents.syncIfLoaded(RecipeAssemblyLine.sAssemblylineRecipes.get(index));
    }
}
