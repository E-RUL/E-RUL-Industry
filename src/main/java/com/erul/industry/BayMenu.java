package com.erul.industry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public final class BayMenu extends Container {
    final EdenModule bay;
    final FaultList faults=new FaultList();
    static final int FLAGS=0,STATE=1,STAGE=2,SECONDS=3,CAP=4,USED=5,PROGRESS=6,TOTAL=7,
        BASE=8,RAGE=9,BONUS=10,DEMAND=11,INPUT=12,ACTIVITY=13,COOL=14,RECIPE=15,
        BATCH_OUT=16,BATCH_MB=17,BATCH_LEVEL=18,NEXT_OUT=19,PORTS=20,DOCK=21,POWER=22,ACTIVE=23,CRYSTAL=24,RAMPANT=25,SERUM=26,METAL=27,STABLE=28,
        POWER_HIGH=29,COST=30,COST_HIGH=31,OFFSET=32;
    static final int FORMED=1,ENABLED=2,LINK=4,READY=8,GUARD=16,DARK=32;
    final int[] data=new int[OFFSET+FaultList.SIZE];
    private long next;
    long feedback;
    BayMenu(EntityPlayer p,EdenModule module){
        bay=module;
        for(int r=0;r<4;r++)for(int col=0;col<9;col++)
            func_75146_a(new Slot(p.field_71071_by,r==3?col:9+r*9+col,14+18*col,146+r*18+(r==3?4:0)));
    }
    @Override public boolean func_75145_c(EntityPlayer p){
        IGregTechTileEntity b=bay.getBaseMetaTileEntity();
        return b!=null && b.getMetaTileEntity()==bay && bay.isValid() && p.field_70170_p==b.getWorld()
            && p.func_70092_e(b.getXCoord()+.5,b.getYCoord()+.5,b.getZCoord()+.5)<=64;
    }
    @Override public ItemStack func_82846_b(EntityPlayer p,int i){
        if(i<0 || i>=36)return null;
        Slot from=func_75139_a(i);
        if(!from.func_75216_d())return null;
        ItemStack stack=from.func_75211_c(),copy=stack.func_77946_l();
        if(!func_75135_a(stack,i<27?27:0,i<27?36:27,false))return null;
        if(stack.field_77994_a==0)from.func_75215_d(null);else from.func_75218_e();
        return copy;
    }
    @Override public boolean func_75140_a(EntityPlayer p,int action){
        if(!func_75145_c(p)||p.field_70170_p.field_72995_K)return false;
        IGregTechTileEntity b=bay.getBaseMetaTileEntity();
        if(action==1 || action==2){
            long tick=b.getWorld().func_82737_E();
            if(tick<next)return false;
            next=tick+10;faults.reset();
            boolean ok=bay.inspect(faults);
            if(action==2 && ok)b.enableWorking();
            return action==1 || ok;
        }
        if(action==3){b.disableWorking();return true;}
        if(!bay.grow)return false;
        bay.inherit(bay.parent());
        if(action==4 || action==5)bay.guard=action==4;
        else if(action>=11 && action<=26){
            bay.amount=action-10;bay.rage=Math.min(bay.rage,bay.amount/4);
        }else if(action>=30 && action<=30+bay.amount/4)bay.rage=action-30;
        else return false;
        bay.custom=true;bay.func_70296_d();
        bay.scheduleRecipeCheck(gregtech.common.tileentities.machines.RecipeCheckReason.IMMEDIATE);
        return true;
    }
    private final int[] stock=new int[6];
    private long scanned=-1;
    private int sampledBatch=-1;
    private void supplies(long tick){
        if(!bay.grow || EdenRecipes.normal==null)return;
        if(!bay.mMachine){java.util.Arrays.fill(stock,0);scanned=-1;return;}
        if(tick<scanned && sampledBatch==bay.mMaxProgresstime)return;
        sampledBatch=bay.mMaxProgresstime;
        scanned=tick+10;
        java.util.Arrays.fill(stock,0);
        ItemStack[] need={EdenRecipes.normal.mInputs[0],EdenRecipes.normal.mInputs[1],EdenRecipes.boost.mInputs[2]};
        for(ItemStack s:bay.getStoredInputs())if(s!=null)for(int i=0;i<3;i++)
            if(gregtech.api.util.GTUtility.areStacksEqual(s,need[i],true))
                stock[i]=(int)Math.min(Integer.MAX_VALUE,(long)stock[i]+s.field_77994_a);
        if(cpw.mods.fml.common.Loader.isModLoaded("gtneverreset") && NetworkPreview.read(bay,need,stock))return;
        for(net.minecraftforge.fluids.FluidStack f:bay.getStoredFluids())if(f!=null)addFluid(stock,f,f.amount);
    }
    static int fluidKey(net.minecraftforge.fluids.FluidStack f){
        return f.getFluid()==Industry.SERUM?3:f.getFluid()==Industry.STABILIZER?5:
            f.isFluidEqual(EdenRecipes.normal.mFluidInputs[1])?4:-1;
    }
    static void addFluid(int[] target,net.minecraftforge.fluids.FluidStack f,int amount){
        int k=fluidKey(f);
        if(k>=0 && amount>0)target[k]=(int)Math.min(Integer.MAX_VALUE,(long)target[k]+amount);
    }
    private int[] snapshot(){
        EdenTile t=bay.parent();
        IGregTechTileEntity b=bay.getBaseMetaTileEntity();
        boolean live=bay.mMaxProgresstime>0;
        int stage=t==null?0:t.stage(),cap=t==null?0:t.parallel();
        int flags=(bay.mMachine?FORMED:0)|(b.isAllowedToWork()?ENABLED:0)|(t!=null?LINK:0)
            |(t!=null && t.ready()?READY:0)|(bay.guard?GUARD:0)|(live && bay.dark?DARK:0);
        int ports=(bay.mInputBusses.isEmpty()?1:0)|(bay.mOutputBusses.isEmpty()?2:0)|(bay.mInputHatches.isEmpty()?4:0);
        int dock=-1;
        if(t!=null)for(int i=0;i<4;i++)if(EdenModule.dock(t.getBaseMetaTileEntity(),i)==bay)dock=i;
        supplies(b.getWorld().func_82737_E());
        long available=t==null?0:t.available(bay);
        long cost=live?-bay.lEUt:0;
        return faults.append(flags,bay.displayStatus(),stage,Ritual.seconds[stage],cap,live?bay.lanes:0,
            bay.mProgresstime,bay.mMaxProgresstime,bay.amount,bay.rage,Ritual.bonus,
            t==null?0:bay.demand(t),t==null?0:bay.input(t),bay.activity,bay.cooldown,bay.recipe,
            live?bay.batchYield:0,live?bay.batchFluid:0,live?bay.batchSignal:0,
            EdenBatch.yieldFor(bay.amount,bay.rage,cap,stage,Ritual.bonus),ports,dock,
            (int)available,stock[0],stock[1],stock[2],stock[3],stock[4],stock[5],
            (int)(available>>>32),(int)cost,(int)(cost>>>32));
    }
    long availablePower(){return (data[POWER]&0xffffffffL)|((long)data[POWER_HIGH]<<32);}
    long batchPower(){return (data[COST]&0xffffffffL)|((long)data[COST_HIGH]<<32);}
    private void send(ICrafting l,int i,int v){
        l.func_71112_a(this,2*i,v&65535);l.func_71112_a(this,2*i+1,v>>>16);
    }
    @Override public void func_75132_a(ICrafting l){
        super.func_75132_a(l);
        int[] now=snapshot();
        for(int i=0;i<now.length;i++)send(l,i,now[i]);
    }
    @Override public void func_75142_b(){
        super.func_75142_b();
        if(field_75149_d.isEmpty())return;
        int[] now=snapshot();
        for(int i=0;i<now.length;i++)if(now[i]!=data[i]){
            for(Object l:field_75149_d)send((ICrafting)l,i,now[i]);
            data[i]=now[i];
        }
    }
    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int id,int v){
        int i=id/2;
        if(id%2==0){data[i]=v&65535;return;}
        data[i]|=v<<16;
        if(i==data.length-1 && data[i]!=0){
            System.arraycopy(data,OFFSET,faults.data,0,FaultList.SIZE);
            FaultOverlay.show(faults);feedback=System.currentTimeMillis()+1600;
        }
    }
}
