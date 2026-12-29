package com.erul.industry;

import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.IndustryAssembly.*;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;
import static gregtech.api.recipe.RecipeMaps.*;
import static thaumcraft.api.aspects.Aspect.*;

import com.dreammaster.item.NHItemList;
import com.erul.industry.Industry.Part;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import java.util.Collection;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;
import WayofTime.alchemicalWizardry.ModItems;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.AspectList;

final class EdenRecipes {
    static final RecipeMap<?> GROW=RecipeMapBuilder.of("erulindustry.recipe.eden_growth")
        .maxIO(3,1,3,0).minInputs(2,2).useSpecialSlot().build();
    static final RecipeMap<?> BRANCH=RecipeMapBuilder.of("erulindustry.recipe.eden_branch")
        .maxIO(5,1,1,0).minInputs(2,0).build();
    static final int BASE_MB = 36;
    static GTRecipe normal,boost;
    // Existing branch indices are stored on operating modules.
    static final int YARONG_BRANCH=6;
    static final GTRecipe[] branches=new GTRecipe[YARONG_BRANCH+1];

    static ItemStack stack(Part kind,int count){
        ItemStack stack=kind.stack();stack.field_77994_a=count;return stack;
    }
    static FluidStack serum(int amount){return new FluidStack(Industry.SERUM,amount);}
    static FluidStack stabilizer(int amount){return new FluidStack(Industry.STABILIZER,amount);}
    static GTRecipeBuilder recipe(ItemStack... in){return GTValues.RA.stdBuilder().itemInputs(in);}
    private static GTRecipe add(RecipeMap<?> map,GTRecipeBuilder builder,int time){
        return add(map,builder,time,RECIPE_UEV);
    }
    private static GTRecipe add(RecipeMap<?> map,GTRecipeBuilder builder,int time,long eu){
        Collection<GTRecipe> entries=builder.duration(time).eut(eu).addTo(map);
        if(entries.isEmpty())throw new IllegalStateException("Rejected Eden recipe in "+map.unlocalizedName);
        return entries.iterator().next();
    }
    private static void assemble(ItemStack result,FluidStack fluid,ItemStack... in){
        NeuralCircuits.validate(in,new FluidStack[]{fluid},false);
        if(in.length>6)throw new IllegalStateException("Too many Eden assembler inputs for "+result);
        add(assemblerRecipes,recipe(in).fluidInputs(fluid).itemOutputs(result),200);
    }
    private static void branch(int index,Part output,int n,ItemStack... parts){
        ItemStack[] in=new ItemStack[parts.length+1];
        in[0]=stack(BLOODSTEEL_CLUSTER,4);
        System.arraycopy(parts,0,in,1,parts.length);
        if(in.length>5)throw new IllegalStateException("Too many differentiation inputs for "+output);
        FluidStack[] fluids=new FluidStack[0];
        if(output==REPLICATOR)fluids=new FluidStack[]{serum(1000)};
        if(index==YARONG_BRANCH)fluids=new FluidStack[]{SubspaceMetals.hes.getMolten(144)};
        NeuralCircuits.validate(in,fluids,false);
        GTRecipeBuilder b=recipe(in).fluidInputs(fluids).itemOutputs(stack(output,n));
        branches[index]=add(BRANCH,b,20*Ritual.seconds[3],index==YARONG_BRANCH?RECIPE_UMV:RECIPE_UEV);
    }
    static void register(){
        ItemStack balance=new ItemStack(thaumcraft.common.config.ConfigItems.itemShard,1,6);
        ItemStack slate=new ItemStack(ModItems.demonicSlate);
        ItemStack star=new ItemStack(Items.field_151156_bN);
        ItemStack mana=Manasteel.getIngots(1);
        // EnergyBattery returns itself on a pedestal. The infusion replaces its central input.
        ThaumcraftApi.addInfusionCraftingRecipe("INFUSION",BLOODSTEEL_MATRIX.stack(),8,
            new AspectList().add(LIFE,256).add(HEAL,128).add(METAL,128).add(MAGIC,128).add(ORDER,64).add(EXCHANGE,64),
            new ItemStack(ModItems.weakBloodOrb),new ItemStack[]{RAW_BLOODSTEEL_MATRIX.stack(),balance,mana,slate,star,
                Field_Generator_UEV.get(1),balance.func_77946_l(),mana.func_77946_l(),slate.func_77946_l(),star.func_77946_l()});
        add(multiblockChemicalReactorRecipes,recipe(stack(AWAKENED_STEM_CELL,16),Infinity.getDust(8),
                PlasmaMembrane.get(8),Circuit_Chip_Stemcell.get(8))
            .fluidInputs(MoltenProtoHalkoniteBase.getFluid(4 * BASE_MB),serum(1000),BioMediumSterilized.getFluid(2000))
            .itemOutputs(RAW_BLOODSTEEL_MATRIX.stack()),400);
        assemble(BLOODSTEEL_CLUSTER.stack(),BioMediumSterilized.getFluid(1000),BLOODSTEEL_MATRIX.stack(),
            Circuit_Board_Bio.get(1),Circuit_Chip_Biocell.get(8),PlasmaMembrane.get(4),
            GTOreDictUnificator.get(OrePrefixes.foil,Gold,8));
        add(multiblockChemicalReactorRecipes,recipe(PlasmaMembrane.get(2),MysteriousCrystal.getDust(1),
                Circuit_Chip_Biocell.get(2),Graphene.getDust(1))
            .fluidInputs(BioMediumSterilized.getFluid(1000),serum(250)).fluidOutputs(stabilizer(1000)),200);
        assemble(StatusHatch.item,SolderingAlloy.getMolten(576),Hull_UEV.get(1),Sensor_UEV.get(1),Emitter_UEV.get(1),
            Circuit_Board_Bio.get(1),Circuit_Chip_Ram.get(16),new ItemStack(Items.field_151132_bS));
        // Build and research all three machines before infusion. The first cluster seeds the controller.
        line(EdenTile.controller.func_77946_l(),RAW_BLOODSTEEL_MATRIX.stack(),RECIPE_UEV,1200,96,480,
            new FluidStack[]{solder(2304),BioMediumSterilized.getFluid(8000),stabilizer(1000),DeepSpace.molten(3,1152)},
            Hull_UIV.get(1),Field_Generator_UEV.get(8),Sensor_UEV.get(4),Emitter_UEV.get(2),Electric_Pump_UEV.get(4),
            Robot_Arm_UEV.get(2),NHItemList.CircuitUEV.get(8),Circuit_Bioprocessor.get(4),Circuit_Board_Bio_Ultra.get(8),
            Circuit_Chip_Biocell.get(32),PlasmaMembrane.get(16),
            metal("wireGt01SuperconductorUEV",16),metal("plateprotohalkonite",8),metal("ringInfinity",8),
            stack(RAW_BLOODSTEEL_MATRIX,4),new ItemStack(MatrixBlocks.FRAME,16));
        line(EdenModule.growthController.func_77946_l(),AWAKENED_STEM_CELL.stack(),RECIPE_UEV,600,48,240,
            new FluidStack[]{solder(1152),BioMediumSterilized.getFluid(3000),serum(500),stabilizer(500)},
            Casing_UEV.get(1),Field_Generator_UEV.get(1),Electric_Pump_UEV.get(4),Electric_Motor_UEV.get(2),Sensor_UEV.get(2),
            NHItemList.CircuitUEV.get(2),Circuit_Board_Bio.get(3),PlasmaMembrane.get(12),Circuit_Chip_Biocell.get(16),
            metal("wireGt01SuperconductorUEV",8),metal("ringOsmiridium",8),DeepSpace.part(2,OrePrefixes.frameGt,2),
            RAW_BLOODSTEEL_MATRIX.stack());
        line(EdenModule.branchController.func_77946_l(),new ItemStack(MatrixBlocks.FRAME,1),RECIPE_UEV,600,64,240,
            new FluidStack[]{solder(1152),DeepSpace.molten(3,576),Lubricant.getFluid(2000),BioMediumSterilized.getFluid(3000)},
            Casing_UEV.get(1),Field_Generator_UEV.get(1),Robot_Arm_UEV.get(2),Circuit_Board_Bio_Ultra.get(3),
            Sensor_UEV.get(2),Emitter_UEV.get(2),Conveyor_Module_UEV.get(2),NHItemList.CircuitUEV.get(4),
            Circuit_Chip_BioCPU.get(8),Circuit_Chip_Biocell.get(8),PlasmaMembrane.get(4),
            metal("wireGt01SuperconductorUEV",8),metal("stickLongTritanium",8),metal("ringInfinity",4),
            RAW_BLOODSTEEL_MATRIX.stack());
        // These retired items exist only in old saves.
        cpw.mods.fml.common.registry.GameRegistry.addShapelessRecipe(EdenModule.growthController.func_77946_l(),GROWTH_MODULE.stack());
        cpw.mods.fml.common.registry.GameRegistry.addShapelessRecipe(EdenModule.branchController.func_77946_l(),BRANCH_MODULE.stack());
        normal=add(GROW,recipe(AWAKENED_STEM_CELL.stack(),MysteriousCrystal.getDust(1))
            .special(BLOODSTEEL_CLUSTER.stack()).fluidInputs(serum(250),MoltenProtoHalkoniteBase.getFluid(BASE_MB))
            .itemOutputs(stack(BLOODSTEEL_CLUSTER,2)),20*Ritual.seconds[3]);
        boost=add(GROW,recipe(stack(AWAKENED_STEM_CELL,4),MysteriousCrystal.getDust(4),RAMPANT_STEM_CELL.stack())
            .special(BLOODSTEEL_CLUSTER.stack()).fluidInputs(serum(1000),MoltenProtoHalkoniteBase.getFluid(4 * BASE_MB),stabilizer(250))
            .itemOutputs(stack(BLOODSTEEL_CLUSTER,8+Ritual.bonus)).ignoreCollision(),20*Ritual.seconds[3]);
        normal.setNeiDesc("完全体基准，未完全体前产量减半");
        boost.setNeiDesc("完全体基准，稳定剂为一档示例","稳定剂按投料比例每批扣一次，与并行无关");
        branch(0,FIBROUS_STEEL,8,Electric_Motor_UEV.get(1),GTModHandler.getIC2Item("carbonFiber",8),
            gtPlusPlus.core.material.MaterialsAlloy.NITINOL_60.getDust(2),GTOreDictUnificator.get("wireFineElectrumFlux",16));
        branch(1,NEURAL_MESH,2,Sensor_UEV.get(1),Circuit_Bioprocessor.get(1),Graphene.getDust(4),
            GTOreDictUnificator.get(OrePrefixes.wireFine,ProtoHalkonite,8));
        branch(2,BONE_PLATE,4,Electric_Piston_UEV.get(1),NaquadahAlloy.getPlates(4),Iridium.getPlates(2),
            DeepSpace.part(2,OrePrefixes.stickLong,2));
        branch(3,MEMBRANE,8,Electric_Pump_UEV.get(1),GTOreDictUnificator.get(OrePrefixes.foil,Polytetrafluoroethylene,8),
            RubberSilicone.getPlates(2),PlasmaMembrane.get(4));
        branch(4,SPIRIT_VESSEL,2,Emitter_UEV.get(1),new ItemStack(ModItems.demonicSlate,2),
            new ItemStack(thaumcraft.common.config.ConfigItems.itemShard,2,6),GTOreDictUnificator.get("ringInfinity",2));
        branch(5,REPLICATOR,2,Robot_Arm_UEV.get(1),Circuit_Board_Bio.get(1),Circuit_Chip_BioCPU.get(2),PlasmaMembrane.get(4));
        branch(YARONG_BRANCH,YARONG_COMPOSITE,2,IndustryMetals.yarong(OrePrefixes.plate,2));
        branches[YARONG_BRANCH].setNeiDesc(StatCollector.func_74838_a("erulindustry.material.yarong.power"),
            StatCollector.func_74838_a("erulindustry.material.yarong.yield"));
        assemble(MUSCLE_BUNDLE.stack(),Lubricant.getFluid(250),stack(FIBROUS_STEEL,2),
            GTOreDictUnificator.get("stickLongTritanium",1),GTOreDictUnificator.get("ringOsmiridium",2),
            GTOreDictUnificator.get("wireFineElectrumFlux",8),DeepSpace.part(1,OrePrefixes.spring,2));
        assemble(LIVING_BED.stack(),BioMediumSterilized.getFluid(1000),stack(REPLICATOR,2),
            Circuit_Board_Bio.get(2),PlasmaMembrane.get(8),Circuit_Chip_Biocell.get(4),
            DeepSpace.part(1,OrePrefixes.frameGt,1),GTOreDictUnificator.get("foilPolybenzimidazole",16));
        assemble(RITUAL_CONDUIT.stack(),SolderingAlloy.getMolten(576),stack(SPIRIT_VESSEL,2),
            Manasteel.getIngots(4),GTOreDictUnificator.get("wireGt01SuperconductorUEV",4),
            GTOreDictUnificator.get("foilOsmiridium",8),DeepSpace.part(2,OrePrefixes.ring,4));
    }
}
