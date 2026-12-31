package com.erul.industry;

import static com.erul.industry.EdenRecipes.stack;
import static com.erul.industry.Industry.Part.*;
import static goodgenerator.api.recipe.GoodGeneratorRecipeMaps.componentAssemblyLineRecipes;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.recipe.RecipeMaps.assemblylineVisualRecipes;
import static gregtech.api.util.GTRecipe.RecipeAssemblyLine.sAssemblylineRecipes;
import static gregtech.api.util.GTRecipeConstants.COAL_CASING_TIER;

import com.erul.industry.Industry.Part;
import goodgenerator.loader.Loaders;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** GTNH 2.9.3. Add manufacturing alternatives to the existing output-indexed TT research. */
enum AdvancedComponents {
    MOTOR(UivComponents.MOTOR, Electric_Motor_UMV,Electric_Motor_UXV,13,14,
        OrePrefixes.ring,OrePrefixes.stickLong,0,BONE_PLATE),
    PISTON(UivComponents.PISTON, Electric_Piston_UMV,Electric_Piston_UXV,8,11,
        OrePrefixes.spring,OrePrefixes.gearGtSmall,1,MUSCLE_BUNDLE),
    PUMP(UivComponents.PUMP, Electric_Pump_UMV,Electric_Pump_UXV,7,10,
        OrePrefixes.ring,OrePrefixes.rotor,2,REPLICATOR),
    ARM(UivComponents.ARM, Robot_Arm_UMV,Robot_Arm_UXV,9,12,
        OrePrefixes.stickLong,OrePrefixes.gearGt,3,null),
    BELT(UivComponents.BELT, Conveyor_Module_UMV,Conveyor_Module_UXV,7,10,
        OrePrefixes.springSmall,OrePrefixes.ring,0,MEMBRANE),
    EMITTER(UivComponents.EMITTER, Emitter_UMV,Emitter_UXV,10,11,
        OrePrefixes.foil,OrePrefixes.stick,4,RITUAL_CONDUIT),
    SENSOR(UivComponents.SENSOR, Sensor_UMV,Sensor_UXV,10,11,
        OrePrefixes.foil,OrePrefixes.ring,2,SPIRIT_VESSEL),
    FIELD(UivComponents.FIELD, Field_Generator_UMV,Field_Generator_UXV,14,15,
        OrePrefixes.frameGt,OrePrefixes.plate,4,LIVING_BED);

    private static final Part[] BLOOD={BLOODSTEEL_CIRCUIT_UEV,BLOODSTEEL_CIRCUIT_UIV,
        BLOODSTEEL_CIRCUIT_UMV,BLOODSTEEL_CIRCUIT_UXV,BLOODSTEEL_CIRCUIT_MAX};
    // GTNH 2.9.3 UXV CoAL, indexed by selector 1..8. Reject upstream bill changes.
    private static final int[] UHV_WRAPS={114,84,42,54,36,48,48,66};
    private final UivComponents type;
    private final ItemList umv,uxv;
    private final int umvSlots,uxvSlots,metal;
    private final OrePrefixes fitting,form;
    private final Part support;

    AdvancedComponents(UivComponents type,ItemList umv,ItemList uxv,int umvSlots,int uxvSlots,
            OrePrefixes fitting,OrePrefixes form,int metal,Part support) {
        this.type=type;
        this.umv=umv;
        this.uxv=uxv;
        this.umvSlots=umvSlots;
        this.uxvSlots=uxvSlots;
        this.fitting=fitting;
        this.form=form;
        this.metal=metal;
        this.support=support;
    }

    static void register() {
        for (AdvancedComponents c : values()) {
            c.add(c.umv,12,TierEU.RECIPE_UIV);
            c.add(c.uxv,13,TierEU.RECIPE_UMV);
        }
    }

    private void add(ItemList output,int tier,long power) {
        ItemStack target=output.get(1);
        RecipeAssemblyLine original=null;
        for (RecipeAssemblyLine r : sAssemblylineRecipes) {
            if (r.mEUt==power && r.mOutput.field_77994_a==1 && GTUtility.areStacksEqual(target,r.mOutput,true)
                && r.mInputs.length==(tier==12 ? umvSlots : uxvSlots)) {
                original=r;
                break;
            }
        }
        GTRecipe batch=null;
        for (GTRecipe r : componentAssemblyLineRecipes.getAllRecipes()) {
            if (r.mEUt!=power || r.mOutputs.length!=1 || r.mOutputs[0].field_77994_a!=64
                || r.getMetadataOrDefault(COAL_CASING_TIER,0)!=tier
                || !GTUtility.areStacksEqual(target,r.mOutputs[0],true)) continue;
            // Keep both GT rubber routes. Offer one discounted batch, as at UIV.
            if (tier==12 && (this==PUMP || this==BELT)) {
                boolean silicone=false;
                for (FluidStack f : r.mFluidInputs) if ("molten.silicone".equals(f.getFluid().getName())) silicone=true;
                if (!silicone) continue;
            }
            batch=r;
            break;
        }
        if (original==null || batch==null) throw new IllegalStateException("Missing original GT component "+output);
        Bill one=bill(tier,original.mInputs,original.mOreDictAlt,false);
        FluidStack[] fluids=UivComponents.fluids(original.mFluidInputs);
        NeuralCircuits.validate(one.inputs(),fluids,false);
        RecipeAssemblyLine r=new RecipeAssemblyLine(original.mResearchItem,original.mResearchTime,
            original.mResearchVoltage,one.inputs(),fluids,target,original.mDuration/2,original.mEUt,one.alternatives());
        r.setPersistentHash(("erulindustry:component:"+output.name()+":1").hashCode());
        sAssemblylineRecipes.add(r);
        UivComponents.syncIfLoaded(r);
        if (GTValues.RA.stdBuilder().itemInputs(one.preview()).fluidInputs(fluids).itemOutputs(target)
            .special(r.newDataStickForNEI("Reads Research result",0L)).duration(r.mDuration)
            .eut(r.mEUt).fake().ignoreCollision().addTo(assemblylineVisualRecipes).isEmpty())
            throw new IllegalStateException("Missing assembly line preview "+output);

        ItemStack[] many=bill(tier,batch.mInputs,null,true).inputs();
        FluidStack[] liquids=UivComponents.fluids(batch.mFluidInputs);
        NeuralCircuits.validate(many,liquids,true);
        // GT loader uses 48000 ticks. CoAL may already be at 4800 while our builder still applies CC.
        if (many.length+1>12 || GTValues.RA.stdBuilder().itemInputs(many).circuit(type.mode)
            .fluidInputs(liquids).itemOutputs(output.get(64)).duration(24000).eut(batch.mEUt)
            .metadata(COAL_CASING_TIER,tier).addTo(componentAssemblyLineRecipes).isEmpty())
            throw new IllegalStateException("Rejected component assembly line "+output);
    }

    private Bill bill(int tier,ItemStack[] in,ItemStack[][] alternatives,boolean batch) {
        boolean top=tier==13;
        int first=this==ARM ? (top ? 7 : 5) : (this==EMITTER || this==SENSOR || this==FIELD) ? 4 : -1;
        int expected=first<0 ? 0 : this==ARM ? 3 : 1;
        int highest=tier+(this==FIELD ? 1 : 0);
        Bill bill=new Bill();
        int selectors=0,circuits=0,lowPacks=0;
        for (int i=0;i<in.length;i++) {
            ItemStack x=in[i];
            if (batch && GTUtility.areStacksEqual(x,GTUtility.getIntegratedCircuit(type.mode),true)) {
                selectors++;
                continue;
            }
            boolean wrap=batch && x.func_77973_b()==Loaders.circuitWrap;
            if (wrap && top && x.func_77960_j()==9) {
                if (lowPacks!=0 || x.field_77994_a!=UHV_WRAPS[type.mode-1])
                    throw new IllegalStateException("Changed UXV UHV wrap input "+name());
                lowPacks=x.field_77994_a;
                continue;
            } else if (batch ? wrap : first>=0 && i>=first && i<first+expected) {
                // TT representatives can vary with ore ordering. Check the loader's quantity and slot.
                int units=this==ARM ? (2<<circuits) : 4;
                if (circuits>=expected || x.field_77994_a!=units*(batch ? 3 : 1)
                    || (batch && x.func_77960_j()!=highest-circuits))
                    throw new IllegalStateException("Changed circuit input "+name()+" tier "+tier+" slot "+i);
                circuits++;
                continue;
            }
            bill.ordinary(x,alternatives==null ? null : alternatives[i]);
        }
        if (circuits!=expected || selectors!=(batch ? 1 : 0) || (lowPacks>0)!=(batch && top))
            throw new IllegalStateException("Changed GT component slots "+name()+" tier "+tier);
        bill.quarter();
        // One wrap contains sixteen circuits. GT bulk manufacturing uses 48 sets per 64 products.
        for (int i=0;i<circuits;i++) {
            int n=this==ARM ? (2<<i) : 4;
            int count=batch ? n*12 : (n+3)/4;
            for (;count>0;count-=64) bill.add(stack(BLOOD[highest-10-i],Math.min(64,count)));
        }
        // 16 UHV per wrap, quarter cost, then 4 UHV per UEV. The factors cancel exactly.
        // Keep the additional processor stacks out of unification and the ordinary bill.
        for (int left=lowPacks;left>0;left-=64)
            bill.add(stack(BLOODSTEEL_CIRCUIT_UEV,Math.min(64,left)));
        int sets=batch ? 48 : 1;
        bill.add(top ? IndustryMetals.yarong(fitting,sets) : DeepSpace.part(3,fitting,sets));
        bill.add(top ? DeepSpace.COUPLED[metal].stack(form,sets) : IndustryMetals.yarong(form,sets));
        // An arm uses the complete living bed, including its paired replicators. UXV uses all 12 slots.
        int units=this==ARM ? (top ? 3 : 2) : type.amount*(top ? 4 : 3)/2;
        bill.add(stack(type.organ,batch ? (this==ARM && !top ? 48 : 64) : units));
        if (support!=null) {
            int extra=this==BELT ? units : top ? 2 : 1;
            bill.add(stack(support,batch ? (top || this==BELT ? 64 : 32) : extra));
        }
        return bill;
    }

    /** Accumulate with ints, and copy only final stacks. No recipe or ore-list stack is ever resized. */
    private static final class Bill {
        private final List<ItemStack> kinds=new ArrayList<>(),items=new ArrayList<>();
        private final List<Integer> amounts=new ArrayList<>();
        private final List<ItemStack[]> choices=new ArrayList<>(),alts=new ArrayList<>();

        void ordinary(ItemStack x,ItemStack[] options) {
            for (int i=0;i<kinds.size();i++) if (GTUtility.areStacksEqual(x,kinds.get(i),false)) {
                amounts.set(i,Math.addExact(amounts.get(i),x.field_77994_a));
                return;
            }
            kinds.add(x);
            amounts.add(x.field_77994_a);
            choices.add(options);
        }

        void quarter() {
            for (int i=0;i<kinds.size();i++) {
                ItemStack[] options=choices.get(i);
                for (int rest=(amounts.get(i)+3)/4;rest>0;rest-=64) {
                    int n=Math.min(rest,64);
                    items.add(GTUtility.copyAmount(n,kinds.get(i)));
                    ItemStack[] scaled=null;
                    if (options!=null && options.length>0) {
                        scaled=new ItemStack[options.length];
                        for (int j=0;j<scaled.length;j++) scaled[j]=GTUtility.copyAmount(n,options[j]);
                    }
                    alts.add(scaled);
                }
            }
        }

        void add(ItemStack x) { items.add(x); alts.add(null); }
        ItemStack[] inputs() { return items.toArray(new ItemStack[0]); }
        ItemStack[][] alternatives() { return alts.toArray(new ItemStack[0][]); }
        Object[] preview() {
            Object[] result=items.toArray();
            for (int i=0;i<result.length;i++) if (alts.get(i)!=null) result[i]=alts.get(i);
            return result;
        }
    }
}
