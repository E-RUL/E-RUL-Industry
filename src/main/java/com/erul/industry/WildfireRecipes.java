package com.erul.industry;

import static com.erul.industry.EdenRecipes.recipe;
import static com.erul.industry.EdenRecipes.stack;
import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.WildfireIntermediate.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;
import static gregtech.api.recipe.RecipeMaps.*;
import static gregtech.api.util.GTRecipeConstants.FUSION_THRESHOLD;
import static thaumcraft.api.aspects.Aspect.ENERGY;
import static thaumcraft.api.aspects.Aspect.ENTROPY;
import static thaumcraft.api.aspects.Aspect.FIRE;
import static thaumcraft.api.aspects.Aspect.MAGIC;
import static thaumcraft.api.aspects.Aspect.ORDER;

import gregtech.api.enums.ItemList;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import static gregtech.api.enums.GTValues.emptyItemStackArray;
import static gregtech.api.enums.GTValues.emptyFluidStackArray;
import net.minecraftforge.fluids.Fluid;
import gtPlusPlus.core.fluids.GTPPFluids;
import java.util.Arrays;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.api.research.ResearchPage;
import thaumcraft.common.config.ConfigItems;

final class WildfireRecipes {
    static InfusionRecipe egg;

    private static FluidStack fuel(int grade, int amount) {
        return new FluidStack(Industry.WILDFIRE[grade], amount);
    }

    static void register() {
        recipe(Uranium.getDust(2), Blaze.getDust(16), EnderPearl.getDust(8), Phosphorus.getDust(8))
            .fluidInputs(Toluene.getFluid(1000)).itemOutputs(WILDFIRE_SHARD.stack())
            .duration(2400).eut(RECIPE_HV).addTo(mixerRecipes);
        recipe(new ItemStack(ConfigItems.itemLootbag, 1, 2)).circuit(17)
            .itemOutputs(WILDFIRE_SHARD.stack()).duration(600).eut(RECIPE_HV).addTo(centrifugeRecipes);

        ItemStack balance = new ItemStack(ConfigItems.itemShard, 1, 6);
        ItemStack star = new ItemStack(Items.field_151156_bN);
        egg = ThaumcraftApi.addInfusionCraftingRecipe("INFUSION", WILDFIRE_EGG.stack(), 8,
            new AspectList().add(FIRE, 128).add(MAGIC, 96).add(ENERGY, 96).add(ENTROPY, 64).add(ORDER, 64),
            star, new ItemStack[]{ItemList.Field_Generator_EV.get(1), balance, Manasteel.getIngots(1),
                ItemList.Emitter_EV.get(1), star.func_77946_l(), balance.func_77946_l(),
                ItemList.Field_Generator_EV.get(1), balance.func_77946_l(), Manasteel.getIngots(1),
                ItemList.Emitter_EV.get(1), star.func_77946_l(), balance.func_77946_l()});

        recipe(WILDFIRE_EGG.stack()).itemOutputs(stack(WILDFIRE_SHARD, 9))
            .duration(100).eut(RECIPE_MV).addTo(hammerRecipes);
        recipe(stack(WILDFIRE_SHARD, 9)).fluidInputs(Thaumium.getMolten(1440)).itemOutputs(WILDFIRE_EGG.stack())
            .duration(1200).eut(RECIPE_EV).addTo(assemblerRecipes);
        recipe(WILDFIRE_SHARD.stack()).itemOutputs(stack(WILDFIRE_DUST, 4))
            .duration(100).eut(RECIPE_MV).addTo(maceratorRecipes);
        recipe(stack(WILDFIRE_DUST, 4)).itemOutputs(WILDFIRE_SHARD.stack())
            .duration(200).eut(RECIPE_HV).addTo(compressorRecipes);

        cultivate();
        refine();
        concentrate();

        // Distinct input pairs select the path. Quantities never disambiguate two fusion recipes.
        for (int grade = 0; grade < 3; grade++) {
            fusion(fuel(grade, 4000), Deuterium.getGas(4000), fuel(grade, 4400), 160L << grade, 32768 << grade);
        }
        fusion(fuel(2, 1000), Tritium.getGas(1000), fuel(3, 1000), 160, 32768);
        fusion(fuel(3, 1000), new FluidStack(SubspaceMetals.AUS_PLASMA, 144), fuel(4, 1000), 640, 131072);
        recipe().circuit(19).fluidInputs(fuel(4, 1_000_000), new FluidStack(SubspaceMetals.AUS_PLASMA, 14400),
                Niobium.getPlasma(10000), Nickel.getPlasma(10000)).fluidOutputs(fuel(5, 1_000_000))
            .duration(2000).eut(133_536_920).addTo(transcendentPlasmaMixerRecipes);
        assimilate(Ethanol.getFluid(1000), 1100, 0, 0);
        assimilate(Methane.getGas(1000), 1100, 0, 0);
        assimilate(new FluidStack(GTPPFluids.Kerosene, 1000), 1300, 1100, 0);
        assimilate(Diesel.getFluid(1000), 1500, 1200, 1050);
        assimilate(NitroFuel.getFluid(1000), 1800, 1400, 1150);
        assimilate(new FluidStack(GTPPFluids.RP1, 1000), 0, 1500, 1200);
        assimilate(new FluidStack(GTPPFluids.H8N4C2O4RocketFuel, 1000), 0, 1800, 1500);
        recipe().circuit(18).fluidInputs(fuel(0, 4000)).itemOutputs(WILDFIRE_DUST.stack())
            .duration(400).eut(RECIPE_HV).addTo(centrifugeRecipes);
        for (WildfireFlight.Grade grade : WildfireFlight.Grade.values()) {
            for (Fluid fluid : Arrays.asList(grade.base, grade.assimilated)) {
                addFuel(rocketFuels, fluid, grade.heat);
                if (grade == WildfireFlight.Grade.CRUDE) addFuel(dieselFuels, fluid, grade.heat);
            }
        }
        WildfireFlight.register();
    }

    private static void cultivate() {
        recipe(stack(WILDFIRE_DUST, 4), Blaze.getDust(8)).fluidInputs(WoodTar.getFluid(2000))
            .fluidOutputs(SLURRY.of(2000)).duration(400).eut(RECIPE_HV).addTo(mixerRecipes);
        recipe().circuit(2).fluidInputs(SLURRY.of(2000)).fluidOutputs(ACTIVATED.of(2000))
            .duration(240).eut(RECIPE_HV).addTo(fluidHeaterRecipes);
        recipe().fluidInputs(ACTIVATED.of(2000), LightFuel.getFluid(4000), Creosote.getFluid(2000), Oxygen.getGas(2000))
            .fluidOutputs(CULTURE.of(8000)).duration(1600).eut(RECIPE_HV).addTo(multiblockChemicalReactorRecipes);
        // Recover a complete seed and one spare dust before stabilizing the liquid.
        recipe().fluidInputs(CULTURE.of(8000)).itemOutputs(stack(WILDFIRE_DUST, 5)).fluidOutputs(FILTRATE.of(8000))
            .duration(600).eut(RECIPE_HV).addTo(centrifugeRecipes);
        recipe(Carbon.getDust(2)).fluidInputs(FILTRATE.of(8000)).fluidOutputs(fuel(0, 8000))
            .duration(360).eut(RECIPE_HV).addTo(mixerRecipes);
    }

    private static void refine() {
        recipe().fluidInputs(fuel(0, 8000), Hydrogen.getGas(8000)).fluidOutputs(HYDROGENATED.of(8000))
            .duration(480).eut(RECIPE_EV).addTo(multiblockChemicalReactorRecipes);
        recipe().fluidInputs(HYDROGENATED.of(8000)).fluidOutputs(HEAVY.of(3000), LIGHT.of(5000))
            .duration(400).eut(RECIPE_EV).addTo(distillationTowerRecipes);
        recipe().fluidInputs(HEAVY.of(3000), Naphtha.getFluid(1000), WoodVinegar.getFluid(1000))
            .fluidOutputs(REFORMATE.of(2000)).duration(400).eut(RECIPE_EV).addTo(multiblockChemicalReactorRecipes);
        recipe().fluidInputs(LIGHT.of(5000), REFORMATE.of(2000), Ethanol.getFluid(1000))
            .fluidOutputs(BLEND.of(7000)).duration(320).eut(RECIPE_EV).addTo(multiblockChemicalReactorRecipes);
        recipe().fluidInputs(BLEND.of(7000)).fluidOutputs(fuel(1, 6000))
            .duration(320).eut(RECIPE_EV).addTo(centrifugeRecipes);
    }

    private static void concentrate() {
        recipe().circuit(11).fluidInputs(LightFuel.getFluid(2000), Naphtha.getFluid(1000), Toluene.getFluid(1000),
                Oxygen.getGas(2000)).fluidOutputs(IGNITER.of(1000))
            .duration(320).eut(RECIPE_IV).addTo(multiblockChemicalReactorRecipes);
        recipe().circuit(12).fluidInputs(WoodTar.getFluid(2000), Creosote.getFluid(1000), Benzene.getFluid(1000),
                NitricAcid.getFluid(1000)).fluidOutputs(PROMOTER.of(1000))
            .duration(320).eut(RECIPE_IV).addTo(multiblockChemicalReactorRecipes);
        recipe().fluidInputs(fuel(1, 6000), IGNITER.of(1000), PROMOTER.of(1000), LiquidOxygen.getFluid(4000))
            .fluidOutputs(CONCENTRATE.of(5000)).duration(480).eut(RECIPE_IV).addTo(multiblockChemicalReactorRecipes);
        recipe().fluidInputs(CONCENTRATE.of(5000), LiquidNitrogen.getFluid(1000)).fluidOutputs(CHILLED.of(5000))
            .duration(320).eut(RECIPE_IV).addTo(vacuumFreezerRecipes);
        recipe(Phosphorus.getDust(2)).fluidInputs(CHILLED.of(5000)).fluidOutputs(fuel(2, 4000))
            .duration(240).eut(RECIPE_IV).addTo(mixerRecipes);
    }

    private static void fusion(FluidStack input, FluidStack reagent, FluidStack output, long startup, int power) {
        recipe().fluidInputs(input, reagent).fluidOutputs(output)
            .metadata(FUSION_THRESHOLD, startup * 1_000_000L).duration(1200).eut(power).addTo(fusionRecipes);
    }

    private static void assimilate(FluidStack reagent, int crude, int refined, int standard) {
        int[] yield = {crude, refined, standard};
        for (WildfireFlight.Grade grade : WildfireFlight.Grade.values()) {
            int amount = yield[grade.ordinal()];
            if (amount == 0) continue;
            recipe().circuit(19).fluidInputs(new FluidStack(grade.base, 1000), reagent.copy())
                .fluidOutputs(new FluidStack(grade.assimilated, amount))
                .duration(200).eut(grade.voltage).addTo(multiblockChemicalReactorRecipes);
        }
    }

    private static void addFuel(RecipeMap<?> map, Fluid fluid, int heat) {
        map.add(new GTRecipe(emptyItemStackArray, emptyItemStackArray, null, null, null, null, null,
            new FluidStack[]{new FluidStack(fluid, 1000)}, emptyFluidStackArray, 0, 0, heat));
    }

    static void publishInfusion() {
        ResearchItem infusion = ResearchCategories.getResearch("INFUSION");
        ResearchPage[] pages = infusion.getPages();
        ResearchPage[] expanded = Arrays.copyOf(pages, pages.length + 1);
        expanded[pages.length] = new ResearchPage(egg);
        infusion.setPages(expanded);
    }
}
