package com.erul.industry;

import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.EdenRecipes.stack;
import static goodgenerator.api.recipe.GoodGeneratorRecipeMaps.componentAssemblyLineRecipes;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.TierEU.RECIPE_UEV;
import static gregtech.api.recipe.RecipeMaps.assemblylineVisualRecipes;
import static gregtech.api.util.GTRecipe.RecipeAssemblyLine.sAssemblylineRecipes;
import static gregtech.api.util.GTRecipeConstants.COAL_CASING_TIER;

import com.erul.industry.Industry.Part;
import goodgenerator.loader.Loaders;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** GTNH 2.9.3. Read the original inputs before pack-wide duration overrides. */
enum UivComponents {
    MOTOR(Electric_Motor_UIV,1,-1,MUSCLE_BUNDLE,2,"ringOsmiridium",1,OrePrefixes.stickLong),
    PISTON(Electric_Piston_UIV,2,-1,BONE_PLATE,2,"stickLongTritanium",2,OrePrefixes.spring),
    PUMP(Electric_Pump_UIV,3,-1,MEMBRANE,4,"foilPolytetrafluoroethylene",2,OrePrefixes.ring),
    ARM(Robot_Arm_UIV,4,5,LIVING_BED,1,"ringTranscendentMetal",3,OrePrefixes.gearGtSmall),
    BELT(Conveyor_Module_UIV,5,-1,MUSCLE_BUNDLE,2,"foilPolybenzimidazole",1,OrePrefixes.springSmall),
    EMITTER(Emitter_UIV,6,4,SPIRIT_VESSEL,2,"wireFineElectrumFlux",3,OrePrefixes.ring),
    SENSOR(Sensor_UIV,7,4,NEURAL_MESH,2,"foilOsmiridium",3,OrePrefixes.foil),
    FIELD(Field_Generator_UIV,8,4,RITUAL_CONDUIT,2,"ringInfinity",2,OrePrefixes.plate);

    final ItemList output;
    final int mode, firstCircuit, amount;
    final Part organ;
    final String fitting;
    final int alloy;
    final OrePrefixes form;

    UivComponents(ItemList output,int mode,int firstCircuit,Part organ,int amount,String fitting,int alloy,OrePrefixes form) {
        this.output=output;
        this.mode=mode;
        this.firstCircuit=firstCircuit;
        this.organ=organ;
        this.amount=amount;
        this.fitting=fitting;
        this.alloy=alloy;
        this.form=form;
    }

    static void register() {
        for (UivComponents component : values()) {
            component.assembly();
            component.coal();
        }
        AdvancedComponents.register();
    }

    private RecipeAssemblyLine original() {
        for (RecipeAssemblyLine r : sAssemblylineRecipes)
            if (r.mEUt==RECIPE_UEV && r.mOutput.field_77994_a==1
                && GTUtility.areStacksEqual(r.mOutput,output.get(1),true)) return r;
        throw new IllegalStateException("Missing UIV assembly line "+name());
    }

    private GTRecipe bulk() {
        for (GTRecipe r : componentAssemblyLineRecipes.getAllRecipes()) {
            if (r.mEUt!=RECIPE_UEV || r.mOutputs.length!=1 || r.mOutputs[0].field_77994_a!=64
                || !GTUtility.areStacksEqual(r.mOutputs[0],output.get(1),true)
                || r.getMetadataOrDefault(COAL_CASING_TIER,0)!=11) continue;
            String branch=(this==PUMP || this==BELT) ? "molten.silicone"
                : (this==MOTOR || this==FIELD) ? "molten.infinity" : null;
            for (FluidStack f : r.mFluidInputs)
                if (branch==null || branch.equals(f.getFluid().getName())) return r;
        }
        throw new IllegalStateException("Missing UIV component assembly line "+name());
    }

    static FluidStack[] fluids(FluidStack[] source) {
        FluidStack[] result=new FluidStack[source.length];
        for (int i=0; i<source.length; i++) {
            if (source[i].amount%4!=0) throw new IllegalStateException("Inexact component fluid cost");
            result[i]=source[i].copy();
            result[i].amount/=4;
        }
        return result;
    }

    private ItemStack[] ingredients(ItemStack[] source,boolean bulk) {
        List<ItemStack> result=new ArrayList<>();
        int circuits=0, selectors=0;
        for (int i=0; i<source.length; i++) {
            ItemStack x=source[i];
            if (bulk && GTUtility.areStacksEqual(x,GTUtility.getIntegratedCircuit(mode),true)) {
                selectors++;
                continue;
            }
            // TT stores the UHV slot as an ore alternative, not necessarily a circuit as representative.
            if (bulk ? x.func_77973_b()==Loaders.circuitWrap
                : firstCircuit>=0 && i>=firstCircuit && i<firstCircuit+(this==ARM ? 3 : 1)) {
                circuits++;
                continue;
            }
            int total=x.field_77994_a;
            while (i+1<source.length && GTUtility.areStacksEqual(x,source[i+1],false))
                total+=source[++i].field_77994_a;
            for (int n=(total+3)/4; n>0; n-=64) result.add(GTUtility.copyAmount(Math.min(n,64),x));
        }
        if (circuits!=(firstCircuit<0 ? 0 : this==ARM ? 3 : 1) || selectors!=(bulk ? 1 : 0))
            throw new IllegalStateException("Unexpected GTNH UIV slots "+name());
        if (firstCircuit>=0) {
            Part tier=this==FIELD ? BLOODSTEEL_CIRCUIT_UMV : BLOODSTEEL_CIRCUIT_UIV;
            result.add(stack(tier,bulk ? (this==ARM ? 24 : 48) : 1));
            if (this==ARM) result.add(stack(BLOODSTEEL_CIRCUIT_UEV,bulk ? 64 : 3));
        }
        // CoAL builds 64 units at the GT bulk rate of 48 sets of fittings.
        result.add(GTOreDictUnificator.get(fitting,bulk ? 48 : 1));
        result.add(DeepSpace.part(alloy,form,bulk ? 48 : 1));
        result.add(stack(organ,bulk ? (this==ARM ? 32 : 64) : amount));
        if (this==ARM) result.add(stack(MUSCLE_BUNDLE,bulk ? 64 : 2));
        if (this==BELT) result.add(stack(MEMBRANE,bulk ? 64 : 2));
        return result.toArray(new ItemStack[0]);
    }

    private void assembly() {
        RecipeAssemblyLine base=original();
        ItemStack[] in=ingredients(base.mInputs,false);
        FluidStack[] fs=fluids(base.mFluidInputs);
        NeuralCircuits.validate(in,fs,false);
        // TT keeps its real sample on the station record. The AL placeholder can be null.
        RecipeAssemblyLine r=new RecipeAssemblyLine(base.mResearchItem,base.mResearchTime,
            base.mResearchVoltage,in,fs,output.get(1),base.mDuration/2,base.mEUt,new ItemStack[in.length][]);
        r.setPersistentHash(("erulindustry:uiv:"+name()+":1").hashCode());
        sAssemblylineRecipes.add(r);
        syncIfLoaded(r);
        if (GTValues.RA.stdBuilder().itemInputs(in).fluidInputs(fs).itemOutputs(r.mOutput)
            .special(r.newDataStickForNEI("Reads Research result",0L)).duration(r.mDuration)
            .eut(r.mEUt).fake().ignoreCollision().addTo(assemblylineVisualRecipes).isEmpty())
            throw new IllegalStateException("Missing UIV preview "+name());
    }

    // findALRecipeByOutput returns the live multimap view. Never trigger early cache construction.
    static void syncIfLoaded(RecipeAssemblyLine r) {
        try {
            Field loaded=AssemblyLineUtils.class.getDeclaredField("loadedALRecipes");
            loaded.setAccessible(true);
            if (loaded.getBoolean(null)) {
                Collection<RecipeAssemblyLine> group=AssemblyLineUtils.findALRecipeByOutput(r.mOutput);
                if (!group.contains(r)) group.add(r);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("GTNH assembly line cache changed",ex);
        }
    }

    private void coal() {
        GTRecipe base=bulk();
        ItemStack[] in=ingredients(base.mInputs,true);
        FluidStack[] fs=fluids(base.mFluidInputs);
        NeuralCircuits.validate(in,fs,true);
        // The GT 2.9.3 loader sets 48000 before pack scaling. Do not scale its live duration twice.
        if (in.length+1>12 || GTValues.RA.stdBuilder().itemInputs(in).circuit(mode)
            .fluidInputs(fs).itemOutputs(output.get(64)).duration(24000)
            .metadata(COAL_CASING_TIER,11).eut(RECIPE_UEV).addTo(componentAssemblyLineRecipes).isEmpty())
            throw new IllegalStateException("Rejected UIV CoAL recipe "+name());
    }
}
