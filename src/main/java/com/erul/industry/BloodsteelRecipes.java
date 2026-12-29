package com.erul.industry;

import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.IndustryAssembly.*;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;

import WayofTime.alchemicalWizardry.ModBlocks;
import bartworks.API.recipe.BartWorksRecipeMaps;
import com.dreammaster.item.NHItemList;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import java.util.Collection;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

final class BloodsteelRecipes {
    private static void added(String name, Collection<GTRecipe> registered) {
        if (registered.isEmpty()) throw new IllegalStateException("Rejected bloodsteel recipe: " + name);
    }

    private static volatile GTRecipe[] discoveryRecipes = new GTRecipe[0];

    static void findDiscoveryRecipes() {
        infusion.mDuration=Ritual.ticks;
        // Show the mature reference cycle even when the pack applies its global accelerator.
        int full=Ritual.seconds[3]*20;
        EdenRecipes.normal.mDuration=EdenRecipes.boost.mDuration=full;
        for(GTRecipe branch:EdenRecipes.branches)branch.mDuration=full;
        java.util.List<GTRecipe> matches=new java.util.ArrayList<>();
        for (String id : new String[]{"bw.recipe.biolab","gtnl.recipe.large_bio_lab"}) {
            RecipeMap<?> map=RecipeMap.ALL_RECIPE_MAPS.get(id);
            if (map==null) continue;
            for (GTRecipe g : map.getAllRecipes()) {
                if (g.mOutputs!=null && g.mOutputs.length==1 && g.mOutputs[0]!=null &&
                    g.mOutputs[0].func_77973_b()==ORIGIN_DISH.item()) matches.add(g);
            }
        }
        discoveryRecipes=matches.toArray(new GTRecipe[0]);
        restoreDiscovery();
    }

    static void restoreDiscovery() {
        for (GTRecipe g : discoveryRecipes)
            if (g.mOutputChances==null) g.setOutputChances(Ritual.discovery);
    }

    static final RecipeMap<?> INFUSION=gregtech.api.recipe.RecipeMapBuilder.of("erulindustry.recipe.life_infusion")
        .maxIO(1,1,0,0).minInputs(1,0).disableRegisterNEI().build();
    static GTRecipe infusion;

    static void register() {
        // The alternate outcome is special data. A second regular output would grant BOTH cells.
        Collection<GTRecipe> entries=GTValues.RA.stdBuilder()
            .itemInputs(PRIMAL_STEM_CELL.stack()).itemOutputs(AWAKENED_STEM_CELL.stack())
            .special(RAMPANT_STEM_CELL.stack()).duration(Ritual.ticks).eut(RECIPE_UHV).addTo(INFUSION);
        added("life infusion",entries);
        infusion=entries.iterator().next();
        // An amount of zero is GT's non-consumed catalyst, not a consumable sensor per roll.
        added("discovery", GTValues.RA.stdBuilder()
            .itemInputs(EmptyPetriDish.get(1), Circuit_Chip_Biocell.get(4), Circuit_Chip_BioCPU.get(1),
                PlasmaMembrane.get(2), Sensor_UEV.get(0))
            .fluidInputs(BioMediumSterilized.getFluid(1000))
            .itemOutputs(ORIGIN_DISH.stack()).outputChances(Ritual.discovery)
            .duration(200).eut(RECIPE_UV).addTo(BartWorksRecipeMaps.bioLabRecipes));

        added("serum", GTValues.RA.stdBuilder()
            .special(ORIGIN_DISH.stack())
            .itemInputs(InfinityCatalyst.getDust(4), Circuit_Chip_Biocell.get(4))
            .fluidInputs(BioMediumSterilized.getFluid(5))
            .fluidOutputs(new FluidStack(Industry.SERUM, 10))
            .metadata(GTRecipeConstants.GLASS, 10)
            .duration(400).eut(RECIPE_UEV).addTo(BartWorksRecipeMaps.bacterialVatRecipes));

        ItemStack stem = PRIMAL_STEM_CELL.stack();
        stem.field_77994_a = 8;
        added("stem", GTValues.RA.stdBuilder()
            .itemInputs(Circuit_Chip_Stemcell.get(16), PlasmaMembrane.get(8), Circuit_Chip_Biocell.get(4),
                MysteriousCrystal.getDust(2))
            .fluidInputs(new FluidStack(Industry.SERUM,1000), UUMatter.getFluid(100), BioMediumSterilized.getFluid(1000))
            .itemOutputs(stem).duration(300).eut(RECIPE_UEV)
            .addTo(RecipeMaps.multiblockChemicalReactorRecipes));

        added("frame", GTValues.RA.stdBuilder()
            .itemInputs(Casing_UEV.get(1), NaquadahAlloy.getPlates(8), Europium.getPlates(4),
                new ItemStack(ModBlocks.ritualStone, 4, 0), Platinum.getPlates(8), DeepSpace.part(1, OrePrefixes.screw, 32))
            .fluidInputs(Polybenzimidazole.getMolten(1152))
            .itemOutputs(new ItemStack(MatrixBlocks.FRAME, 16))
            .duration(200).eut(RECIPE_UEV).addTo(RecipeMaps.assemblerRecipes));
        // The first activation must be possible before any living bloodsteel is available.
        line(MatrixBlocks.CONTROLLER.func_77946_l(), PRIMAL_STEM_CELL.stack(), RECIPE_UEV, 900, 64, 360,
            new FluidStack[]{solder(1728), DeepSpace.molten(2, 1152), BioMediumSterilized.getFluid(4000),
                EdenRecipes.serum(500)},
            Hull_UIV.get(1), Field_Generator_UEV.get(2), Electric_Pump_UEV.get(4), Emitter_UEV.get(4),
            Sensor_UEV.get(2), NHItemList.CircuitUEV.get(4), Circuit_Bioprocessor.get(4),
            Circuit_Board_Bio.get(4), PlasmaMembrane.get(16), metal("wireGt01SuperconductorUEV", 16),
            metal("ringInfinity", 8), metal("plateTritanium", 16), new ItemStack(MatrixBlocks.FRAME, 16),
            new ItemStack(WayofTime.alchemicalWizardry.ModItems.demonicSlate, 8));
    }
}
