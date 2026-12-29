package com.erul.industry;

import static com.erul.industry.EdenRecipes.recipe;
import static com.erul.industry.EdenRecipes.stack;
import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.IndustryAssembly.line;
import static com.erul.industry.IndustryAssembly.solder;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.OrePrefixes.*;
import static gregtech.api.enums.TierEU.*;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;
import tectech.thing.CustomItemList;

final class StarIndustry {
    private static final int ID = 31911;
    private static Item die, survey, array;

    static void register() {
        if (GregTechAPI.METATILEENTITIES[ID] != null) throw new IllegalStateException("Occupied Star Forge ID " + ID);
        die = new StarTool("star_die");
        survey = new StarTool("star_survey");
        array = new StarTool("star_array");
        new StarForge(ID);
    }

    static void recipes() {
        if (recipe(Shape_Mold_Casing.get(0), DeepSpace.part(3, plate, 8), DeepSpace.part(3, ring, 4),
                DeepSpace.part(3, screw, 16), IndustryMetals.yarong(plate, 2))
                .fluidInputs(DeepSpace.molten(2, 576)).itemOutputs(new ItemStack(die))
                .duration(400).eut(RECIPE_UIV).addTo(RecipeMaps.assemblerRecipes).size() != 1) {
            throw new IllegalStateException("Failed to register Z-3 forming die");
        }

        line(GregTechAPI.METATILEENTITIES[ID].getStackForm(1), new ItemStack(die), RECIPE_UMV, 1200, 256, 900,
            new FluidStack[]{solder(4608), SubspaceMetals.aus.getMolten(2304), DeepSpace.molten(3, 2304),
                Materials.DimensionallyShiftedSuperfluid.getFluid(4000)},
            CustomItemList.Machine_Multi_MoltenModule.get(1), DeepSpace.part(1, frameGt, 16),
            DeepSpace.part(2, gearGt, 8), DeepSpace.part(2, ring, 16), new ItemStack(die, 4),
            stack(YARONG_COMPOSITE, 8), CustomItemList.Godforge_MagneticConfinementCasing.get(4),
            DeepSpace.coupledPlate(1, 8), DeepSpace.coupledPlate(2, 4), Field_Generator_UMV.get(2),
            Robot_Arm_UMV.get(4), stack(BLOODSTEEL_CIRCUIT_UMV, 4), Circuit_Chip_Optical.get(32));

        // The research station takes the first find. The line must be runnable before the second one.
        line(new ItemStack(survey), IndustryMetals.fragment(1), RECIPE_UMV, 800, 128, 480,
            new FluidStack[]{solder(2304), SubspaceMetals.aus.getMolten(1152), Materials.SuperCoolant.getFluid(4000)},
            Sensor_UMV.get(4), Emitter_UMV.get(2), DeepSpace.part(1, frameGt, 4), DeepSpace.part(2, ring, 8),
            DeepSpace.part(3, foil, 32), DeepSpace.coupledPlate(1, 4), stack(BLOODSTEEL_CIRCUIT_UMV, 2),
            stack(NEURAL_MESH, 8), Circuit_Chip_Optical.get(16));
        line(new ItemStack(array), new ItemStack(survey), RECIPE_UXV, 1200, 512, 900,
            new FluidStack[]{solder(9216), SubspaceMetals.aus.getMolten(4608), DeepSpace.molten(3, 4608),
                Materials.DimensionallyShiftedSuperfluid.getFluid(8000)},
            new ItemStack(survey, 4), Sensor_UXV.get(8), Emitter_UXV.get(4), Field_Generator_UXV.get(2),
            IndustryMetals.gravityRing(4), IndustryMetals.bearing(2), IndustryMetals.starPlate(16),
            DeepSpace.coupledPlate(4, 8), stack(BLOODSTEEL_CIRCUIT_UXV, 4), Circuit_Chip_Optical.get(64));

        form(1, Shape_Mold_Plate, IndustryMetals.starPlate(1), 12601, RECIPE_UMV, 200);
        form(4, Shape_Mold_Casing, IndustryMetals.lining(1), 13501, RECIPE_UMV, 400);
        form(8, Shape_Mold_Bottle, IndustryMetals.vessel(1), 14101, RECIPE_UMV, 600);
        form(6, Shape_Mold_Ring, IndustryMetals.gravityRing(1), 15001, RECIPE_UXV, 600);
        form(16, Shape_Mold_Block, IndustryMetals.bearing(1), 16001, RECIPE_UXV, 1000);
        if (FMLCommonHandler.instance().getSide().isClient()) StarDiscoveryNEI.register();
    }

    private static void form(int count, ItemList mold, ItemStack product, int heat, long voltage, int ticks) {
        if (recipe(IndustryMetals.fragment(count), mold.get(0)).itemOutputs(product).specialValue(heat)
                .duration(ticks).eut(voltage).addTo(StarForge.SHAPING).size() != 1) {
            throw new IllegalStateException("Failed to register star shaping for " + product);
        }
    }

    static void loadComplete() {
        // Intergalactic fills its distance index in postInit by iterating every recipe in the map.
        StarMining.register(survey, array);
        guardSurveyResearch("otht.recipe.DeepSeikoAL");
        guardSurveyResearch("tst.recipe.AssemblyLineWithoutResearchRecipeMap.name");
    }

    private static void guardSurveyResearch(String key) {
        RecipeMap<?> map = RecipeMap.ALL_RECIPE_MAPS.get(key);
        if (map == null) return;
        // DeepSeiko rebuilds after loadComplete. GTNL defers TST's copy until its late recipe pass.
        map.appendRecipeTransformer(StarIndustry::disableSurveyCopy);
        map.getAllRecipes().forEach(StarIndustry::disableSurveyCopy);
    }

    private static void disableSurveyCopy(GTRecipe recipe) {
        for (ItemStack output : recipe.mOutputs) {
            if (output != null && output.func_77973_b() == survey) {
                recipe.mEnabled = false;
                recipe.mHidden = true;
                return;
            }
        }
    }

    private static final class StarTool extends Item {
        StarTool(String name) {
            func_77655_b(Industry.ID + "." + name);
            func_111206_d(Industry.ID + ":starforge/" + name);
            func_77637_a(Industry.TAB);
            GameRegistry.registerItem(this, name);
        }

        @Override @SideOnly(Side.CLIENT) @SuppressWarnings({"rawtypes", "unchecked"})
        public void func_77624_a(ItemStack item, EntityPlayer player, List lines, boolean advanced) {
            lines.add("§6◆ §f" + StatCollector.func_74838_a(func_77658_a() + ".tip"));
        }
    }
}
