package com.erul.industry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public final class EdenMenu extends Container {
    final EdenTile t;
    boolean formed,on;
    int stage,goal;
    int issue,px,py,pz,issues;
    final FaultList faults=new FaultList();
    int count,target,capacity,lanes,seconds;
    long watts;
    final int[] states=new int[4];
    final int[] detail=new int[24],ages=new int[8];
    private static final int POWER_HIGH=58,OFFSET=POWER_HIGH+1;
    private final int[] prev=new int[OFFSET+FaultList.SIZE];
    private long nextCheck;
    int checks;
    long feedback;
    EdenMenu(EntityPlayer p,EdenTile tile){
        t=tile;
        for(int i=0;i<5;i++){
            final boolean seed=i==0;
            func_75146_a(new Slot(seed?t:t.modules,seed?t.getControllerSlotIndex():i-1,seed?24:87+(i-1)*32,104){
                @Override public boolean func_75214_a(ItemStack s){return false;}
                @Override public boolean func_82869_a(EntityPlayer player){return !seed || !t.busy() || !t.getBaseMetaTileEntity().isAllowedToWork();}
                @Override @SideOnly(Side.CLIENT) public boolean func_111238_b(){return seed || func_75216_d();}
                @Override public int func_75219_a(){return seed?64:1;}
            });
        }
        for(int r=0;r<4;r++)for(int c=0;c<9;c++)
            func_75146_a(new Slot(p.field_71071_by,r==3?c:9+r*9+c,14+18*c,146+r*18+(r==3?4:0)));
    }
    @Override public boolean func_75145_c(EntityPlayer p){
        IGregTechTileEntity b=t.getBaseMetaTileEntity();
        return b!=null && b.getMetaTileEntity()==t && t.isValid() && p.field_70170_p==b.getWorld()
            && p.func_70092_e(b.getXCoord()+.5,b.getYCoord()+.5,b.getZCoord()+.5)<=64;
    }
    @Override public boolean func_75140_a(EntityPlayer p,int action){
        if(!func_75145_c(p)||p.field_70170_p.field_72995_K)return false;
        IGregTechTileEntity b=t.getBaseMetaTileEntity();
        if(action==1 || action==2){
            long tick=b.getWorld().func_82737_E();
            if(tick<nextCheck)return false;
            nextCheck=tick+10;
            EdenCheck run=t.inspect(p);
            faults.reset();System.arraycopy(run.faults.data,0,faults.data,0,FaultList.SIZE-1);
            issue=run.first;px=run.x;py=run.y;pz=run.z;issues=run.count;checks++;
            boolean valid=t.mMachine;
            if(action==2 && valid)b.enableWorking();
            return action==1 || valid;
        }
        if(action==3){b.disableWorking();return true;}
        if(action==45 || action==46 || action==47 || action==48){
            int delta=action==45?-128:action==46?128:action==47?-1024:1024;
            t.target=Math.max(0,Math.min(EdenTile.CAP,t.target+delta));t.func_70296_d();return true;
        }
        return false;
    }
    @Override public ItemStack func_75144_a(int i,int button,int mode,EntityPlayer p){
        if(i==0 && mode==0 && (button==0 || button==1)){
            ItemStack cursor=p.field_71071_by.func_70445_o();
            if(cursor!=null){
                if(EdenTile.seed(cursor) && !cursor.func_77942_o()){
                    int limit=button==0?EdenTile.CAP:t.seeds()+1;
                    t.deposit(cursor,limit);
                    if(cursor.field_77994_a==0)p.field_71071_by.func_70437_b(null);
                }
                return null;
            }
        }
        return super.func_75144_a(i,button,mode,p);
    }
    @Override public ItemStack func_82846_b(EntityPlayer p,int i){
        if(i<0 || i>=41)return null;
        Slot from=func_75139_a(i);
        if(!from.func_75216_d() || !from.func_82869_a(p))return null;
        ItemStack s=from.func_75211_c(),before=s.func_77946_l();
        if(i<5){
            if(!func_75135_a(s,5,41,true))return null;
        }else{
            if(t.deposit(s,EdenTile.CAP)<=0)return null;
        }
        if(s.field_77994_a==0)from.func_75215_d(null);else from.func_75218_e();
        from.func_82870_a(p,s);
        return before;
    }
    private int[] values(){
        int flags=(t.mMachine?1:0)|(t.getBaseMetaTileEntity().isAllowedToWork()?2:0)|(t.displayDark?8:0);
        int total=0;
        long power=0;
        for(int i=0;i<4;i++){
            EdenModule bay=t.child(i);
            states[i]=bay==null?-1:!bay.mMachine?11:!bay.getBaseMetaTileEntity().isAllowedToWork()?15:bay.displayStatus();
            int k=i*6;
            detail[k]=bay==null?0:bay.grow?1:2;
            boolean live=bay!=null && bay.mMaxProgresstime>0;
            detail[k+1]=live?bay.lanes:0;
            detail[k+2]=live?bay.mProgresstime:0;
            detail[k+3]=live?bay.mMaxProgresstime:0;
            detail[k+4]=live?bay.batchYield:0;
            detail[k+5]=live?bay.recipe:-1;
            if(!live)continue;
            total+=bay.lanes;
            if((t.work&(1<<i))!=0)power-=bay.lEUt;
        }
        int[] base=faults.append(flags,t.growth,t.work,t.errors,t.displayStatus,t.progressLeft,t.progressTotal,checks,
            t.stage(),EdenTile.thresholds[Math.min(3,t.stage()+1)],t.docks,issue,px,py,pz,issues,
            t.seeds(),t.target,t.parallel(),total,Ritual.seconds[t.stage()],(int)power,
            states[0],states[1],states[2],states[3]);
        int[] all=java.util.Arrays.copyOf(base,OFFSET+FaultList.SIZE);
        System.arraycopy(base,26,all,OFFSET,FaultList.SIZE);
        System.arraycopy(detail,0,all,26,detail.length);
        System.arraycopy(EdenTile.thresholds,0,all,50,4);
        System.arraycopy(Ritual.seconds,0,all,54,4);
        all[POWER_HIGH]=(int)(power>>>32);
        return all;
    }
    private void send(ICrafting l,int i,int v){
        l.func_71112_a(this,i*2,v&65535);l.func_71112_a(this,i*2+1,v>>>16);
    }
    @Override public void func_75132_a(ICrafting l){
        super.func_75132_a(l);
        int[] cur=values();
        for(int i=0;i<cur.length;i++)send(l,i,cur[i]);
    }
    @Override public void func_75142_b(){
        super.func_75142_b();
        if(field_75149_d.isEmpty())return;
        int[] cur=values();
        for(int i=0;i<cur.length;i++)if(cur[i]!=prev[i]){
            for(Object l:field_75149_d)send((ICrafting)l,i,cur[i]);
            prev[i]=cur[i];
        }
    }
    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int id,int value){
        int i=id/2;
        if(id%2==0){prev[i]=value&65535;return;}
        int v=prev[i]|value<<16;
        if(i>=OFFSET){
            faults.data[i-OFFSET]=v;
            if(i==OFFSET+FaultList.SIZE-1 && v!=0)FaultOverlay.show(faults);
            return;
        }
        if(i==POWER_HIGH){watts=(watts&0xffffffffL)|((long)v<<32);return;}
        if(i>=50){ages[i-50]=v;return;}
        if(i>=26){detail[i-26]=v;return;}
        switch(i){
            case 0:formed=(v&1)!=0;on=(v&2)!=0;t.dark=(v&8)!=0;break;
            case 1:t.growth=v;break;
            case 2:t.activeSlots=v;break;
            case 3:t.failedSlots=v;break;
            case 4:t.status=v;break;
            case 5:t.remaining=v;break;
            case 6:t.total=v;break;
            case 7:if(v!=checks)feedback=System.currentTimeMillis()+12000;checks=v;break;
            case 8:stage=v;break;
            case 9:goal=v;break;
            case 10:t.docks=v;break;
            case 11:issue=v;break;
            case 12:px=v;break;
            case 13:py=v;break;
            case 14:pz=v;break;
            case 15:issues=v;break;
            case 16:count=v;t.reserve=Math.max(0,v-(EdenTile.seed(t.getControllerSlot())?t.getControllerSlot().field_77994_a:0));break;
            case 17:target=v;break;
            case 18:capacity=v;break;
            case 19:lanes=v;break;
            case 20:seconds=v;break;
            case 21:watts=(watts&0xffffffff00000000L)|(v&0xffffffffL);break;
            default:states[i-22]=v;
        }
    }
}
