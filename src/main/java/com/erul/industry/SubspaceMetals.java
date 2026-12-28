package com.erul.industry;

import static com.erul.industry.EdenRecipes.recipe;
import static gregtech.api.enums.OrePrefixes.*;
import static gregtech.api.recipe.RecipeMaps.*;
import bartworks.API.WerkstoffAdderRegistry;
import bartworks.system.material.Werkstoff;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.GTValues;
import gregtech.api.util.GTRecipe;
import net.minecraft.item.ItemStack;
import gregtech.api.enums.TextureSet;
import gregtech.api.enums.TierEU;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

/** Stable BartWorks metadata. Generate working forms and molten cells, without ores or decomposition. */
final class SubspaceMetals {
    static Werkstoff hes, aus;
    static final Fluid HES_PLASMA = plasma("hes");
    static final Fluid AUS_PLASMA = plasma("aus");

    private static Fluid plasma(String key) {
        return new Fluid("plasma." + key).setGaseous(true).setTemperature(30000).setLuminosity(15);
    }

    static void register() {
        WerkstoffAdderRegistry.addWerkstoffAdder(() -> {
            hes = metal(30571, "Hes", new short[]{130,225,255,0}, TextureSet.SET_SHINY, 236);
            aus = metal(30572, "Aus", new short[]{255,197,72,0}, TextureSet.SET_METALLIC, 288);
        });
        if (!FluidRegistry.registerFluid(HES_PLASMA) || !FluidRegistry.registerFluid(AUS_PLASMA))
            throw new IllegalStateException("Duplicate subspace plasma");
    }

    private static Werkstoff metal(int id, String name, short[] color, TextureSet texture, int mass) {
        if (Werkstoff.werkstoffHashMap.containsKey((short)id)) throw new IllegalStateException("Occupied Werkstoff " + id);
        return new Werkstoff(color, name, name,
            new Werkstoff.Stats().setMass(mass).setProtons(mass/2).setMeltingPoint(name.equals("Hes") ? 3273 : 2273).setBoilingPoint(12800),
            Werkstoff.Types.MATERIAL, new Werkstoff.GenerationFeatures().onlyDust().addMetalItems()
                .addSimpleMetalWorkingItems().addCraftingMetalWorkingItems().addMolten()
                .addMetalCraftingSolidifierRecipes().addMetaSolidifierRecipes(), id, texture);
    }

    static void recipes() {
        finish(hes, "Hes", Industry.Part.HES_PLASMA, HES_PLASMA);
        finish(aus, "Aus", Industry.Part.AUS_PLASMA, AUS_PLASMA);
    }

    static void alignSprings() {
        // A rod contains 72 L. BW generates a one-for-one bender recipe for a 36 L small spring.
        for (Werkstoff metal : new Werkstoff[]{hes, aus}) {
            ItemStack rod = metal.get(stick);
            ItemStack small = metal.get(springSmall);
            for (GTRecipe r : benderRecipes.getAllRecipes()) {
                if (r.mInputs.length != 2 || r.mOutputs.length != 1 || !rod.func_77969_a(r.mInputs[0])
                        || !small.func_77969_a(r.mOutputs[0]) || r.mInputs[0].field_77994_a != 1) continue;
                r.mOutputs[0] = metal.get(springSmall, 2);
            }
        }
    }

    private static void finish(Werkstoff metal, String symbol, Industry.Part cell, Fluid plasma) {
        OreDictionary.registerOre("cellPlasma" + symbol, cell.stack());
        // A bidirectional Forge container would also allow refilling these retired items.
        recipe(cell.stack()).itemOutputs(ItemList.Cell_Empty.get(1)).fluidOutputs(new FluidStack(plasma, 1000))
            .duration(16).eut(TierEU.RECIPE_LV).addTo(fluidExtractionRecipes);
        if (metal.getBridgeMaterial() != null) metal.getBridgeMaterial().mPlasma = plasma;
        // BartWorks generates the forming recipes. Complete the missing melt-back routes.
        for (OrePrefixes type : new OrePrefixes[]{block, foil, frameGt, gearGt, gearGtSmall, bolt, screw, ring, rotor, spring, springSmall}) {
            int volume=(int)(type.getMaterialAmount()*144/GTValues.M);
            ItemStack part=metal.get(type);
            boolean exists=false;
            for (GTRecipe r:fluidExtractionRecipes.getAllRecipes()) {
                if (r.mInputs.length==1 && part.func_77969_a(r.mInputs[0])) { exists=true; break; }
            }
            if (!exists && volume>0) recipe(part).fluidOutputs(metal.getMolten(volume))
                .duration(100).eut(TierEU.RECIPE_IV).addTo(fluidExtractionRecipes);
        }
        recipe().circuit(24).fluidInputs(metal.getMolten(144)).fluidOutputs(new FluidStack(plasma,144))
            .duration(40).eut(TierEU.RECIPE_UIV).addTo(fluidHeaterRecipes);
        recipe().fluidInputs(new FluidStack(plasma,144)).fluidOutputs(metal.getMolten(144))
            .duration(40).eut(TierEU.RECIPE_UV).addTo(vacuumFreezerRecipes);
    }
}
