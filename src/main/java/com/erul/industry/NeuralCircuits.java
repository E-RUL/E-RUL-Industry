package com.erul.industry;

import static com.erul.industry.EdenRecipes.*;
import static com.erul.industry.Industry.Part.*;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;
import static gregtech.api.recipe.RecipeMaps.*;
import com.dreammaster.item.NHItemList;
import com.erul.industry.Industry.Part;
import goodgenerator.loader.Loaders;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gtPlusPlus.core.material.MaterialMisc;
import java.util.Arrays;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import tectech.recipe.TTRecipeAdder;

final class NeuralCircuits {
    private static final Part[] PARTS = {BLOODSTEEL_CIRCUIT_UEV, BLOODSTEEL_CIRCUIT_UIV,
        BLOODSTEEL_CIRCUIT_UMV, BLOODSTEEL_CIRCUIT_UXV, BLOODSTEEL_CIRCUIT_MAX};
    private static final String[] ORES = {"circuitUEV","circuitUIV","circuitUMV","circuitUXV","circuitMAX"};
    // Materials.UEV through MAX use these canonical names in GTNH 2.9.3.
    private static final String[] GT_ORES = {"circuitBio","circuitOptical","circuitExotic","circuitCosmic","circuitTranscendent"};
    private static final NHItemList[] SEEDS = {NHItemList.CircuitUEV, NHItemList.CircuitUIV,
        NHItemList.CircuitUMV, NHItemList.CircuitUXV, NHItemList.CircuitMAX};

    static void registerOres() {
        for (int i=0; i<PARTS.length; i++) {
            ItemStack item = PARTS[i].stack();
            OreDictionary.registerOre(ORES[i], item);
            OreDictionary.registerOre(GT_ORES[i], item);
            isolate(item);
        }
    }

    // GT listens to Forge OreRegisterEvent and may attach ItemData on its own.
    private static void isolate(ItemStack item) {
        GTOreDictUnificator.addToBlacklist(item);
        if (GTOreDictUnificator.getItemData(item)!=null) GTOreDictUnificator.removeItemData(item);
    }

    private static ItemStack wire(Materials material) {
        return wire(material,16);
    }

    static void recipes() {
        for (Part part : PARTS) isolate(part.stack());
        add(0, RECIPE_UEV, stack(BLOODSTEEL_CLUSTER,4), Circuit_Chip_Biocell.get(8),
            stack(AWAKENED_STEM_CELL,4), wire(ProtoHalkonite), Circuit_Board_Bio.get(2),
            Circuit_Chip_BioCPU.get(4), Circuit_Parts_TransistorASMD.get(16), Circuit_Chip_Ram.get(16));
        add(1, RECIPE_UIV, stack(BLOODSTEEL_CLUSTER,8), Circuit_Bioprocessor.get(2),
            PlasmaMembrane.get(4), wire(TranscendentMetal), Circuit_Board_Bio_Ultra.get(2),
            Circuit_Chip_Optical.get(4), Circuit_Parts_CapacitorASMD.get(16), DeepSpace.part(3,OrePrefixes.foil,16));
        add(2, RECIPE_UMV, stack(SPIRIT_VESSEL,2), Circuit_Board_Bio_Ultra.get(4),
            RAMPANT_STEM_CELL.stack(), GTOreDictUnificator.get("wireFineHypogen",16), Circuit_Board_Optical.get(2),
            Circuit_Chip_Optical.get(8), Circuit_Parts_TransistorASMD.get(32), Circuit_Chip_Ram.get(32));
        add(3, RECIPE_UXV, stack(RITUAL_CONDUIT,2), LIVING_BED.stack(),
            stack(RAMPANT_STEM_CELL,2), Circuit_Chip_BioCPU.get(16), wire(SuperconductorUMVBase),
            Circuit_Board_Optical.get(4), Circuit_Chip_Optical.get(16), Circuit_Parts_CapacitorASMD.get(32),
            Circuit_Chip_Ram.get(64), DeepSpace.coupledPlate(2,2));
        add(4, RECIPE_MAX, stack(RITUAL_CONDUIT,4), stack(LIVING_BED,2),
            stack(RAMPANT_STEM_CELL,4), Circuit_Chip_BioCPU.get(32), Circuit_Board_Bio_Ultra.get(16),
            wire(SuperconductorUMVBase,32), Circuit_Board_Optical.get(8), Circuit_Chip_Optical.get(32),
            Circuit_Parts_TransistorASMD.get(64), Circuit_Parts_CapacitorASMD.get(64),
            DeepSpace.coupledPlate(4,4), DeepSpace.coupledPlate(5,2));
    }

    private static ItemStack wire(Materials material,int n) {
        return GTOreDictUnificator.get(OrePrefixes.wireFine, material, n);
    }

    private static int ticks(int i) { return 400+200*i; }

    private static void add(int i, long voltage, ItemStack... materials) {
        int factor=1<<i, time=ticks(i), rate=32*factor, eut=Math.toIntExact(voltage);
        ItemStack research=(i==0 ? NEURAL_MESH : PARTS[i-1]).stack();
        ItemStack[] inputs=new ItemStack[materials.length+2];
        inputs[0]=SEEDS[i].get(1);
        inputs[1]=stack(NEURAL_MESH,2*factor);
        System.arraycopy(materials,0,inputs,2,materials.length);
        FluidStack[] fluids=new FluidStack[i<3 ? 3 : 4];
        fluids[0]=serum(500*factor);
        fluids[1]=MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(576*factor);
        fluids[2]=i==0 ? BioMediumSterilized.getFluid(1000) : stabilizer(250*factor);
        if (i>=3) fluids[3]=DimensionallyShiftedSuperfluid.getFluid(250*factor);
        validate(inputs,fluids,false);
        // The ItemStack[] overload preserves the exact dreamcraft seed, including at MAX.
        int before=RecipeAssemblyLine.sAssemblylineRecipes.size();
        if (!TTRecipeAdder.addResearchableAssemblylineRecipe(research, rate*time, rate, eut, 1,
                inputs, fluids, stack(PARTS[i],2), time, eut) || RecipeAssemblyLine.sAssemblylineRecipes.size()!=before+1)
            throw new IllegalStateException("Failed research recipe for "+ORES[i]);
        UivComponents.syncIfLoaded(RecipeAssemblyLine.sAssemblylineRecipes.get(before));
    }

    static void validate(ItemStack[] in, FluidStack[] fluids, boolean coal) {
        if (in.length>(coal ? 12 : 16) || fluids.length>(coal ? 12 : 4))
            throw new IllegalStateException("Bloodsteel recipe exceeds input slots");
        for (ItemStack x : in)
            if (x==null || x.func_77973_b()==null || x.field_77994_a<1 || x.field_77994_a>64)
                throw new IllegalStateException("Invalid bloodsteel ingredient "+x);
        for (FluidStack f : fluids)
            if (f==null || f.getFluid()==null || f.amount<=0)
                throw new IllegalStateException("Invalid bloodsteel fluid "+f);
    }

    private static boolean neural(ItemStack stack) {
        if (stack!=null) for (Part part : PARTS) if (stack.func_77973_b()==part.item()) return true;
        return false;
    }

    private static boolean target(ItemStack out, int mode) {
        if (out==null) return false;
        if (mode==16) return out.func_77973_b()==Loaders.circuitWrap;
        for (NHItemList seed : SEEDS) if (GTUtility.areStacksEqual(seed.get(1),out,true)) return true;
        return false;
    }

    // B scales visual recipes on registration and AL definitions again during server startup.
    // Keep these five fixed batch times aligned, without touching other recipes or global settings.
    private static int circuitTime(ItemStack seed, ItemStack out) {
        if (out!=null && out.field_77994_a==2) for (int i=0; i<PARTS.length; i++)
            if (out.func_77973_b()==PARTS[i].item() && GTUtility.areStacksEqual(seed,SEEDS[i].get(1),true))
                return ticks(i);
        return 0;
    }

    private static void alignTimes() {
        for (RecipeAssemblyLine r : RecipeAssemblyLine.sAssemblylineRecipes) {
            if (r.mInputs.length==0) continue;
            int time=circuitTime(r.mInputs[0],r.mOutput);
            if (time>0) r.mDuration=time;
        }
        for (GTRecipe r : assemblylineVisualRecipes.getAllRecipes()) {
            if (r.mInputs.length==0 || r.mOutputs.length!=1) continue;
            int time=circuitTime(r.mInputs[0],r.mOutputs[0]);
            if (time>0) r.mDuration=time;
        }
    }

    static void guard() {
        alignTimes();
        for (Part part : PARTS) {
            ItemStack item=part.stack();
            isolate(item);
            if (GTOreDictUnificator.getAssociation(item)!=null || !GTOreDictUnificator.isBlacklisted(item)
                || !GTUtility.areStacksEqual(item,GTOreDictUnificator.get(item),true))
                throw new IllegalStateException("Circuit unification leak: "+part.key);
        }
        guard(formingPressRecipes,24);
        guard(assemblerRecipes,16);
    }

    private static void guard(RecipeMap<?> map,int mode) {
        ItemStack selector=GTUtility.getIntegratedCircuit(mode);
        for (GTRecipe r : map.getAllRecipes()) {
            if (!r.mEnabled || !Arrays.stream(r.mOutputs).anyMatch(x -> target(x,mode))
                || !Arrays.stream(r.mInputs).anyMatch(x -> GTUtility.areStacksEqual(x,selector,true))) continue;
            if (r instanceof GTRecipe.GTRecipe_WithAlt) {
                GTRecipe.GTRecipe_WithAlt a=(GTRecipe.GTRecipe_WithAlt)r;
                if (a.mOreDictAlt!=null) for (int j=0; j<a.mOreDictAlt.length; j++) {
                    ItemStack[] choices=a.mOreDictAlt[j];
                    if (choices==null || !Arrays.stream(choices).anyMatch(NeuralCircuits::neural)) continue;
                    a.mOreDictAlt[j]=Arrays.stream(choices).filter(x -> !neural(x)).toArray(ItemStack[]::new);
                    if (a.mOreDictIds!=null && j<a.mOreDictIds.length) a.mOreDictIds[j]=-1;
                }
            }
            // Check the effective GT matcher too, including any cached inputs.
            for (GTRecipe.RecipeItemInput in : r.getCachedCombinedItemInputs())
                for (Part part : PARTS) if (in.matchesRecipe(GTOreDictUnificator.getItemData(part.stack()),part.stack()))
                    throw new IllegalStateException("Unsafe circuit conversion #"+mode+" for "+part.key);
        }
    }
}
