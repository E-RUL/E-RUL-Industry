package com.erul.industry;

import static com.erul.industry.EdenRecipes.recipe;
import static com.erul.industry.EdenRecipes.stack;
import static com.erul.industry.Industry.Part.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;
import static gregtech.api.recipe.RecipeMaps.*;
import static gregtech.api.util.GTRecipeConstants.FUSION_THRESHOLD;
import static thaumcraft.api.aspects.Aspect.*;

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

        // One pass returns a whole seed and one spare dust.
        recipe(WILDFIRE_SHARD.stack(), Blaze.getDust(8))
            .fluidInputs(new FluidStack(GTPPFluids.Kerosene, 6000), Oxygen.getGas(2000))
            .itemOutputs(stack(WILDFIRE_DUST, 5)).fluidOutputs(fuel(0, 8000))
            .duration(3600).eut(RECIPE_HV).addTo(multiblockChemicalReactorRecipes);
        recipe().fluidInputs(fuel(0, 2000), Hydrogen.getGas(2000), new FluidStack(GTPPFluids.RP1, 500))
            .fluidOutputs(fuel(1, 1500)).duration(600).eut(RECIPE_EV).addTo(multiblockChemicalReactorRecipes);
        recipe().fluidInputs(fuel(1, 1500), LiquidOxygen.getFluid(1000), Benzene.getFluid(500))
            .fluidOutputs(fuel(2, 1000)).duration(400).eut(RECIPE_IV).addTo(multiblockChemicalReactorRecipes);

        // Distinct input pairs select the path. Quantities never disambiguate two fusion recipes.
        fusion(0, Deuterium.getGas(4000), 0, 20000, 160, 32768);
        fusion(1, Deuterium.getGas(4000), 1, 10000, 320, 65536);
        fusion(2, Deuterium.getGas(4000), 2, 5000, 640, 131072);
        fusion(2, Tritium.getGas(1000), 3, 1000, 160, 32768);
        fusion(3, new FluidStack(SubspaceMetals.AUS_PLASMA, 144), 4, 1000, 640, 131072);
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

    private static void fusion(int grade, FluidStack reagent, int output, int amount, long startup, int power) {
        recipe().fluidInputs(fuel(grade, 1000), reagent).fluidOutputs(fuel(output, amount))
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
