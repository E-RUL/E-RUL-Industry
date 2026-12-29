package com.erul.industry;

import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.IndustryAssembly.*;
import static com.erul.industry.SubspaceBlocks.Part.*;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;

import com.dreammaster.item.NHItemList;
import com.erul.industry.SubspaceBlocks.Part;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMaps;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Batch sizes refer to finished structures, not single machine installations. */
final class SubspaceRecipes {
    private static ItemStack part(Part p,int n){
        ItemStack s=p.stack();s.field_77994_a=n;return s;
    }
    private static ItemStack bio(Industry.Part p,int n){return EdenRecipes.stack(p,n);}
    private static ItemStack glass(){
        for(int i=0;i<16;i++)
            if(bartworks.API.BorosilicateGlass.getTier(bartworks.API.BorosilicateGlass.getGlassBlock(),i)==8)
                return new ItemStack(bartworks.API.BorosilicateGlass.getGlassBlock(),8,i);
        throw new IllegalStateException("Missing UV borosilicate glass");
    }
    private static void assemble(Part out,int amount,long voltage,int time,FluidStack f,ItemStack... in){
        NeuralCircuits.validate(in,new FluidStack[]{f},false);
        if(in.length>6 || EdenRecipes.recipe(in).fluidInputs(f).itemOutputs(part(out,amount))
                .duration(time).eut(voltage).addTo(RecipeMaps.assemblerRecipes).isEmpty())
            throw new IllegalStateException("Failed assembler recipe "+out);
    }

    private static void wirelessHatch(boolean output) {
        DeepSpace myr = DeepSpace.COUPLED[3], veyr = DeepSpace.COUPLED[0];
        // The wired hatches are already research samples for the collector and reactor.
        ItemStack sample = output ? myr.stack(OrePrefixes.ring, 1) : veyr.stack(OrePrefixes.stickLong, 1);
        ItemStack wired = output ? VoidHatch.outputItem : VoidHatch.inputItem;
        ItemStack result = output ? VoidHatch.wirelessOutputItem : VoidHatch.wirelessInputItem;
        line(result.func_77946_l(), sample, RECIPE_UMV, 600, 128, 360,
            new FluidStack[]{solder(1152), DimensionallyShiftedSuperfluid.getFluid(1000), SuperCoolant.getFluid(4000)},
            wired.func_77946_l(), Hull_UMV.get(1), Field_Generator_UMV.get(1), Emitter_UMV.get(output ? 2 : 1),
            Sensor_UMV.get(output ? 1 : 2), myr.stack(OrePrefixes.ring, 4), veyr.stack(OrePrefixes.stickLong, 4),
            metal("wireGt01SuperconductorUMV", 4), bio(BLOODSTEEL_CIRCUIT_UMV, 2), part(CONDUIT, 4));
    }

    static void register(){
        wirelessHatch(true);
        wirelessHatch(false);
        assemble(CASING,32,RECIPE_UV,160,Polytetrafluoroethylene.getMolten(2304),
            metal("frameGtTungstenSteel",8),metal("plateTungstenSteel",32),metal("plateNaquadahAlloy",16),
            metal("foilPolybenzimidazole",32),metal("screwHSSS",64),DeepSpace.part(1,OrePrefixes.plate,16));
        assemble(FRAME,64,RECIPE_UHV,200,DeepSpace.molten(1,1152),
            metal("frameGtHSSS",16),metal("stickLongTritanium",32),metal("plateNaquadahAlloy",16),
            metal("screwTungstenSteel",64),DeepSpace.part(1,OrePrefixes.stickLong,32),metal("ringOsmiridium",16));
        assemble(ARMOR,16,RECIPE_UHV,240,NaquadahAlloy.getMolten(1152),
            metal("plateDoubleTungstenSteel",32),metal("plateOsmiridium",16),metal("plateNaquadahAlloy",16),
            metal("screwHSSS",32),metal("foilPolybenzimidazole",32),DeepSpace.part(2,OrePrefixes.plate,8));
        assemble(GLASS,8,RECIPE_UHV,200,Polybenzimidazole.getMolten(1152),
            glass(),metal("foilPolytetrafluoroethylene",32),metal("ringOsmiridium",8),metal("foilGold",16),
            DeepSpace.part(1,OrePrefixes.frameGt,2),bio(MEMBRANE,2));
        assemble(COMPOSITE,16,RECIPE_UEV,240,Polybenzimidazole.getMolten(1152),
            part(CASING,16),bio(BONE_PLATE,4),bio(FIBROUS_STEEL,8),metal("plateNaquadahAlloy",16),
            metal("plateTritanium",8),DeepSpace.part(2,OrePrefixes.screw,32));
        // Mass-produced cladding and field conductors for the large floating arrays.
        assemble(PRECISION,64,RECIPE_UEV,120,Polybenzimidazole.getMolten(576),
            part(CASING,16),part(ARMOR,2),metal("foilOsmiridium",32),metal("screwHSSS",32),
            metal("plateTritanium",8),DeepSpace.part(3,OrePrefixes.plate,4));
        line(part(PHASE,64),PRECISION.stack(),RECIPE_UIV,320,64,240,
            new FluidStack[]{solder(576),NaquadahAlloy.getMolten(576),SuperCoolant.getFluid(1000)},
            part(FRAME,8),part(CASING,8),metal("wireGt01SuperconductorUEV",4),metal("foilPolybenzimidazole",16),
            metal("wireFineElectrumFlux",32),DeepSpace.part(2,OrePrefixes.ring,16),metal("plateTritanium",8),
            metal("wireGt01SuperconductorUIV",2),Circuit_Chip_Optical.get(4),NHItemList.CircuitUIV.get(1));
        assemble(NERVE,32,RECIPE_UIV,160,Polybenzimidazole.getMolten(576),
            part(COMPOSITE,4),bio(NEURAL_MESH,2),Circuit_Chip_Biocell.get(8),metal("wireFineElectrumFlux",16),
            Circuit_Board_Bio.get(2),metal("foilPolytetrafluoroethylene",32));
        line(part(PROJECTOR,32),PHASE.stack(),RECIPE_UIV,400,96,300,
            new FluidStack[]{solder(864),Polybenzimidazole.getMolten(576),SuperCoolant.getFluid(2000),
                DimensionallyShiftedSuperfluid.getFluid(250)},
            part(PRECISION,8),part(PHASE,8),part(NERVE,2),Emitter_UIV.get(1),part(GLASS,2),Circuit_Chip_Optical.get(4),
            Sensor_UIV.get(1),NHItemList.CircuitUIV.get(2),metal("wireGt01SuperconductorUIV",4),
            metal("ringTranscendentMetal",4),metal("foilOsmiridium",16));
        line(part(ACTUATOR,8),MUSCLE_BUNDLE.stack(),RECIPE_UEV,300,32,180,
            new FluidStack[]{solder(576),Lubricant.getFluid(2000),DeepSpace.molten(2,576)},
            metal("frameGtHSSS",4),metal("ringTranscendentMetal",8),metal("screwprotohalkonite",16),
            bio(MUSCLE_BUNDLE,8),bio(BONE_PLATE,4),bio(FIBROUS_STEEL,8),metal("stickLongTritanium",8),
            Electric_Motor_UIV.get(1),Electric_Piston_UIV.get(1),Robot_Arm_UIV.get(1),bio(BLOODSTEEL_CIRCUIT_UIV,2),bio(BLOODSTEEL_CIRCUIT_UEV,4));
        line(part(FEEDBACK,6),ACTUATOR.stack(),RECIPE_UEV,360,48,240,
            new FluidStack[]{solder(864),Polybenzimidazole.getMolten(576),BioMediumSterilized.getFluid(1000)},
            Circuit_Board_Bio_Ultra.get(2),Circuit_Chip_BioCPU.get(8),Circuit_Chip_Ram.get(32),DeepSpace.part(3,OrePrefixes.ring,6),
            bio(NEURAL_MESH,8),bio(MEMBRANE,4),Sensor_UIV.get(2),Emitter_UIV.get(1),
            bio(BLOODSTEEL_CIRCUIT_UIV,2),metal("wireFineElectrumFlux",32),metal("foilPolybenzimidazole",16),part(GLASS,2));
        line(part(PLATE,16),FEEDBACK.stack(),RECIPE_UEV,320,48,240,
            new FluidStack[]{solder(576),Polytetrafluoroethylene.getMolten(1152),SuperCoolant.getFluid(2000)},
            DeepSpace.part(3,OrePrefixes.plate,8),metal("foilOsmiridium",32),metal("ringInfinity",4),Circuit_Chip_Optical.get(4),
            bio(MEMBRANE,8),bio(NEURAL_MESH,4),metal("plateTritanium",16),metal("foilPolybenzimidazole",32),
            metal("wireGt01SuperconductorUEV",8),Sensor_UIV.get(1),Conveyor_Module_UIV.get(1));
        // The upstream emitter already unlocks the next tier. Give the winding its own seed.
        line(part(COIL,8),COMPOSITE.stack(),RECIPE_UEV,400,64,300,
            new FluidStack[]{solder(1152),Polybenzimidazole.getMolten(2304),SuperCoolant.getFluid(4000)},
            DeepSpace.part(2,OrePrefixes.frameGt,4),metal("wireFineElectrumFlux",64),Circuit_Chip_UHPIC.get(16),
            metal("wireGt01SuperconductorUEV",32),metal("wireGt16NiobiumTitanium",16),metal("ringInfinity",8),
            metal("foilPolybenzimidazole",32),Emitter_UIV.get(2),bio(BLOODSTEEL_CIRCUIT_UEV,2),bio(BLOODSTEEL_CIRCUIT_UIV,2),part(FRAME,8));
        line(part(CONDUIT,16),COIL.stack(),RECIPE_UEV,360,64,320,
            new FluidStack[]{solder(864),SuperCoolant.getFluid(2000),Polytetrafluoroethylene.getMolten(1152)},
            DeepSpace.part(1,OrePrefixes.stickLong,16),metal("plateTritanium",8),metal("screwprotohalkonite",32),
            part(CASING,16),metal("foilPolybenzimidazole",32),metal("plateprotohalkonite",4),metal("ringTranscendentMetal",8),
            metal("wireGt01SuperconductorUEV",8),Electric_Pump_UIV.get(1),Sensor_UIV.get(1),bio(MEMBRANE,4),bio(BLOODSTEEL_CIRCUIT_UIV,2),part(FEEDBACK,2));
        line(part(CONSTRAINT,4),CONDUIT.stack(),RECIPE_UIV,600,128,600,
            new FluidStack[]{solder(2304),DimensionallyShiftedSuperfluid.getFluid(1000),SuperCoolant.getFluid(4000)},
            DeepSpace.part(2,OrePrefixes.frameGt,4),metal("ringInfinity",8),Circuit_Chip_Optical.get(4),
            metal("plateTranscendentMetal",8),metal("plateprotohalkonite",4),Field_Generator_UIV.get(2),
            Emitter_UIV.get(1),Sensor_UIV.get(1),bio(BLOODSTEEL_CIRCUIT_UEV,4),bio(BLOODSTEEL_CIRCUIT_UIV,4),
            metal("wireGt01SuperconductorUIV",4),part(FEEDBACK,2));
        line(part(TRACK,32),PLATE.stack(),RECIPE_UIV,480,96,400,
            new FluidStack[]{solder(1152),SuperCoolant.getFluid(4000),Lubricant.getFluid(2000)},
            DeepSpace.part(3,OrePrefixes.stickLong,16),metal("screwprotohalkonite",32),metal("ringTranscendentMetal",8),
            metal("stickLongTritanium",32),metal("wireGt01SuperconductorUEV",16),part(FRAME,16),
            metal("plateCosmicNeutronium",4),Emitter_UIV.get(1),Conveyor_Module_UIV.get(1),bio(BLOODSTEEL_CIRCUIT_UIV,1));
        if(EdenRecipes.recipe(part(CONSTRAINT,1),part(COIL,2),Sensor_UIV.get(1),Field_Generator_UIV.get(1),
                bio(BLOODSTEEL_CIRCUIT_UIV,2),metal("ringInfinity",4)).fluidInputs(DeepSpace.molten(2,1152))
                .itemOutputs(ANCHOR_CORE.stack()).duration(400).eut(RECIPE_UIV).addTo(RecipeMaps.assemblerRecipes).isEmpty())
            throw new IllegalStateException("Missing anchor recipe");
        line(SubspacePlant.controller(PlantLayout.Kind.DISH), VoidHatch.outputItem, RECIPE_UIV,600,96,360,
            new FluidStack[]{solder(1728),SubspaceMetals.hes.getMolten(2304),SuperCoolant.getFluid(4000)},
            DeepSpace.part(1,OrePrefixes.frameGt,8),metal("plateCosmicNeutronium",8),Circuit_Chip_Optical.get(16),
            metal("wireGt01SuperconductorUIV",8),
            Hull_UIV.get(1),Sensor_UIV.get(4),Emitter_UIV.get(2),part(FEEDBACK,6),part(PLATE,16),
            part(PROJECTOR,8),bio(BLOODSTEEL_CIRCUIT_UIV,6),VoidHatch.outputItem.func_77946_l());
        line(SubspacePlant.controller(PlantLayout.Kind.REACTOR), VoidHatch.inputItem, RECIPE_UIV,800,128,480,
            new FluidStack[]{solder(2304),SubspaceMetals.aus.getMolten(2304),SuperCoolant.getFluid(8000)},
            DeepSpace.part(2,OrePrefixes.frameGt,8),metal("plateTranscendentMetal",16),metal("ringInfinity",16),
            metal("wireGt01SuperconductorUIV",16),Electric_Pump_UIV.get(2),
            Hull_UIV.get(1),Field_Generator_UIV.get(4),Emitter_UIV.get(4),part(CONSTRAINT,4),part(COIL,16),
            part(FEEDBACK,4),bio(BLOODSTEEL_CIRCUIT_UIV,8),VoidHatch.inputItem.func_77946_l());
        line(SubspacePlant.controller(PlantLayout.Kind.SIPHON), PROJECTOR.stack(), RECIPE_UIV,600,96,360,
            new FluidStack[]{solder(1728),SubspaceMetals.hes.getMolten(2304),Lubricant.getFluid(4000)},
            DeepSpace.part(1,OrePrefixes.frameGt,8),metal("foilPolybenzimidazole",64),metal("ringTranscendentMetal",16),
            metal("plateCosmicNeutronium",8),Electric_Motor_UIV.get(2),
            Hull_UIV.get(1),Electric_Pump_UIV.get(4),Sensor_UIV.get(2),part(PLATE,16),part(CONDUIT,8),
            part(PROJECTOR,8),part(FEEDBACK,4),bio(BLOODSTEEL_CIRCUIT_UIV,6));
        line(SubspacePlant.controller(PlantLayout.Kind.ACCELERATOR), TRACK.stack(), RECIPE_UIV,800,128,480,
            new FluidStack[]{solder(2304),SubspaceMetals.aus.getMolten(2304),SuperCoolant.getFluid(8000)},
            DeepSpace.part(3,OrePrefixes.frameGt,8),metal("ringInfinity",16),metal("wireGt01SuperconductorUIV",16),
            metal("plateCosmicNeutronium",8),Emitter_UIV.get(4),
            Hull_UIV.get(1),Field_Generator_UIV.get(4),Robot_Arm_UIV.get(4),part(TRACK,32),part(COIL,16),
            part(CONSTRAINT,4),part(FEEDBACK,4),bio(BLOODSTEEL_CIRCUIT_UIV,8));
        line(StabilizerTile.item.func_77946_l(),ANCHOR_CORE.stack(),RECIPE_UIV,600,128,600,
            new FluidStack[]{solder(2304),SuperCoolant.getFluid(8000),DimensionallyShiftedSuperfluid.getFluid(1000)},
            DeepSpace.part(2,OrePrefixes.frameGt,8),metal("plateTranscendentMetal",16),metal("wireGt01SuperconductorUIV",16),
            Hull_UIV.get(1),Field_Generator_UIV.get(2),Emitter_UIV.get(4),Sensor_UIV.get(4),Electric_Motor_UIV.get(2),
            bio(BLOODSTEEL_CIRCUIT_UMV,2),bio(BLOODSTEEL_CIRCUIT_UIV,4),part(FEEDBACK,4),part(ACTUATOR,4),
            part(COIL,8),part(CONSTRAINT,4),part(CONDUIT,8));
        line(PulseTile.item.func_77946_l(),CONSTRAINT.stack(),RECIPE_UIV,1200,256,1200,
            new FluidStack[]{solder(9216),SuperCoolant.getFluid(32000),DimensionallyShiftedSuperfluid.getFluid(8000),
                DeepSpace.molten(3,4608)},
            Hull_UIV.get(1),Field_Generator_UIV.get(16),Emitter_UIV.get(32),Sensor_UIV.get(32),Electric_Motor_UIV.get(8),
            Robot_Arm_UIV.get(8),bio(BLOODSTEEL_CIRCUIT_UMV,16),bio(BLOODSTEEL_CIRCUIT_UIV,32),part(FEEDBACK,32),
            part(ACTUATOR,16),part(COIL,32),part(CONSTRAINT,16),part(CONDUIT,32),metal("plateTranscendentMetal",16),
            metal("wireGt01SuperconductorUIV",16),metal("screwprotohalkonite",32));
    }
}

