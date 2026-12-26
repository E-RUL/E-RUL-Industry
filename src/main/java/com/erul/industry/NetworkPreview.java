package com.erul.industry;

import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch;
import gregtech.api.metatileentity.implementations.*;
import gregtech.api.util.GTUtility;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import gregtech.common.tileentities.machines.MTEHatchInputME;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Only loaded with GTNeverReset. Sample matching information slots on the server
 * between recipe checks. This uses the hatch's policy-aware preview, never a withdrawal.
 * Waiting for the periodic refresh alone leaves new, idle configurations reporting zero. */
final class NetworkPreview {
    static boolean read(EdenModule bay,ItemStack[] need,int[] stock){
        int[] network=new int[6];
        for(MTEHatchInputBus b:bay.mInputBusses){
            if(!(b instanceof SuperAdvancedMEInputBus) || !b.isValid())continue;
            SuperAdvancedMEInputBus bus=(SuperAdvancedMEInputBus)b;
            if(!bus.isAllowedToWork())continue;
            MTEHatchInputBusME.Slot[] slots=bus.getStorageSlots();
            for(int i=0;i<slots.length;i++){
                MTEHatchInputBusME.Slot s=slots[i];
                if(s==null || s.config==null)continue;
                for(int k=0;k<3;k++)if(GTUtility.areStacksEqual(s.config,need[k],true)){
                    try{bus.updateInformationSlot(i);}
                    catch(appeng.me.GridAccessException offline){break;}
                    network[k]=Math.max(network[k],s.extractedAmount);
                    break;
                }
            }
        }
        // The normal GT view has no NR items, but includes 1 mB per configured ME fluid.
        // Read real tanks separately if the assembly's companion fluid hatch is present.
        boolean advanced=false;
        for(MTEHatchInput h:bay.mInputHatches)if(h instanceof SuperAdvancedMEInputHatch)advanced=true;
        if(advanced)for(MTEHatchInput h:bay.mInputHatches){
            if(h==null || !h.isValid())continue;
            if(h instanceof SuperAdvancedMEInputHatch){
                SuperAdvancedMEInputHatch me=(SuperAdvancedMEInputHatch)h;
                if(!me.isAllowedToWork())continue;
                MTEHatchInputME.Slot[] slots=me.getStorageSlots();
                for(int i=0;i<slots.length;i++){
                    if(slots[i]==null || slots[i].config==null)continue;
                    int k=BayMenu.fluidKey(slots[i].config);
                    if(k<0)continue;
                    try{me.updateInformationSlot(i);}
                    catch(appeng.me.GridAccessException offline){continue;}
                    network[k]=(int)Math.min(Integer.MAX_VALUE,Math.max(network[k],me.getRecipeAvailableAmount(i)));
                }
            }else if(h instanceof MTEHatchInputME){
                // Other ME displays also expose marks, never treat those as physical stock.
                continue;
            }else if(h instanceof MTEHatchMultiInput){
                for(FluidStack f:((MTEHatchMultiInput)h).getStoredFluid())if(f!=null)BayMenu.addFluid(stock,f,f.amount);
            }else if(h instanceof MTEHatchInputDebug){
                for(FluidStack f:((MTEHatchInputDebug)h).getFluidList())if(f!=null)BayMenu.addFluid(stock,f,Integer.MAX_VALUE);
            }else{
                FluidStack f=h.getFillableStack();
                if(f!=null)BayMenu.addFluid(stock,f,f.amount);
            }
        }
        // Multiple ME views of a material are aliases, not additional copies.
        for(int i=0;i<stock.length;i++)stock[i]=(int)Math.min(Integer.MAX_VALUE,(long)stock[i]+network[i]);
        return advanced;
    }
}
