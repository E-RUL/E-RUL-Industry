package com.erul.industry;

import cpw.mods.fml.common.network.IGuiHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class MatrixMenu extends Container {
    final MatrixTile tile;
    static final int CHECK=7, ENABLE=8, DISABLE=9, LIMIT_BASE=20;
    final FaultList faults=new FaultList();
    private static final int OFFSET=16;
    private final int[] previous=new int[OFFSET+FaultList.SIZE];
    private int refresh,checks;
    private long nextCheck;
    boolean formed,enabled;
    long checkedUntil;
    static final int ORB_X=18;
    public static final class Handler implements IGuiHandler {
        @Override public Object getServerGuiElement(int id,EntityPlayer p,World w,int x,int y,int z){
            TileEntity t=w.func_147438_o(x,y,z);
            if(!(t instanceof gregtech.api.interfaces.tileentity.IGregTechTileEntity))return null;
            Object m=((gregtech.api.interfaces.tileentity.IGregTechTileEntity)t).getMetaTileEntity();
            if(id==MagicMenu.GUI && m instanceof MagicHatch && ((MagicHatch)m).canUse(p))
                return new MagicMenu(p,(MagicHatch)m);
            if(id==ResearchHub.GUI && m instanceof ResearchHub) {
                ResearchMenu menu=new ResearchMenu(p,(ResearchHub)m);
                return menu.func_75145_c(p)?menu:null;
            }
            if(id==5)return IndustryConsole.server(p,m);
            if(id==6)return MegaIndustry.server(p,m);
            if(id==JingweiName.GUI && m instanceof Jingwei) {
                JingweiName name=new JingweiName(p,(Jingwei)m);
                return w.field_72995_K ? name : name.container();
            }
            if(id==7)return Jingwei.server(p,m);
            if(id==FactoryUpgrades.GUI && m instanceof FactoryUpgrades.Host)
                return new FactoryUpgradeMenu(p,(gregtech.api.interfaces.tileentity.IGregTechTileEntity)t);
            if(id==4 && m instanceof StabilizerTile)return new PulseMenu((StabilizerTile)m);
            if(id==3 && m instanceof PulseTile)return new PulseMenu((PulseTile)m);
            if(id==2 && m instanceof EdenModule)return new BayMenu(p,(EdenModule)m);
            if(id==1 && m instanceof EdenTile)return new EdenMenu(p,(EdenTile)m);
            return id==0 && m instanceof MatrixTile?new MatrixMenu(p,(MatrixTile)m):null;
        }
        @Override @SideOnly(Side.CLIENT) public Object getClientGuiElement(int id,EntityPlayer p,World w,int x,int y,int z){
            Object result=getServerGuiElement(id,p,w,x,y,z);
            if(result==null)return null;
            if(result instanceof MagicMenu)return new MagicScreen((MagicMenu)result);
            if(result instanceof ResearchMenu)return new ResearchScreen((ResearchMenu)result);
            if(id==5)return IndustryConsole.client(result);
            if(id==6)return MegaIndustry.client(result);
            if(result instanceof JingweiName)return ((JingweiName)result).screen();
            if(id==7)return Jingwei.client(result);
            if(result instanceof FactoryUpgradeMenu)return new FactoryUpgradeScreen((FactoryUpgradeMenu)result);
            if(result instanceof PulseMenu)return new PulseScreen((PulseMenu)result);
            if(result instanceof BayMenu)return new BayScreen((BayMenu)result);
            if(result instanceof EdenMenu)return new EdenScreen((EdenMenu)result);
            return result instanceof MatrixMenu ? new MatrixScreen((MatrixMenu)result) : null;
        }
    }
    MatrixMenu(EntityPlayer player, final MatrixTile machine){
        tile=machine;
        tile.syncResearch();
        func_75146_a(new Slot(tile,tile.getControllerSlotIndex(),ORB_X,111){
            @Override public boolean func_75214_a(ItemStack s){return !machine.busy() && MatrixTile.isOrb(s);}
            @Override public int func_75219_a(){return 1;}
            @Override public boolean func_82869_a(EntityPlayer p){return !machine.busy();}
        });
        for(int row=0;row<4;row++) for(int col=0;col<9;col++)
            func_75146_a(new Slot(player.field_71071_by,row==3?col:9+row*9+col,14+18*col,146+row*18+(row==3?4:0)));
    }
    @Override public boolean func_75145_c(EntityPlayer p){
        gregtech.api.interfaces.tileentity.IGregTechTileEntity base=tile.getBaseMetaTileEntity();
        return base!=null && base.getMetaTileEntity()==tile && tile.isValid() && p.field_70170_p==base.getWorld()
            && p.func_70092_e(base.getXCoord()+.5,base.getYCoord()+.5,base.getZCoord()+.5)<=64;
    }
    @Override public boolean func_75140_a(EntityPlayer p,int action){
        if(!func_75145_c(p) || p.field_70170_p.field_72995_K)return false;
        gregtech.api.interfaces.tileentity.IGregTechTileEntity base=tile.getBaseMetaTileEntity();
        if(action==CHECK || action==ENABLE){
            long tick=p.field_70170_p.func_82737_E();
            if(action==CHECK){
                if(tick<nextCheck)return false;
                nextCheck=tick+10;
            }
            faults.reset();
            boolean ok=tile.inspect(faults);
            checks++;
            if(action==ENABLE && ok)base.enableWorking();
            tile.refreshBalance();
            return action==CHECK || ok;
        }
        if(action==DISABLE){base.disableWorking();return true;}
        tile.syncResearch();
        if(tile.busy())return false;
        if(action>LIMIT_BASE && action<=LIMIT_BASE+tile.maxBatch()){
            tile.limit=action-LIMIT_BASE;
            tile.followTeam=tile.limit==tile.maxBatch();
            tile.func_70296_d();
            return true;
        }
        return false;
    }
    @Override public ItemStack func_82846_b(EntityPlayer p,int index){
        Slot slot=func_75139_a(index);
        if(slot==null || !slot.func_75216_d() || !slot.func_82869_a(p))return null;
        ItemStack s=slot.func_75211_c(), before=s.func_77946_l();
        if(index==0) {
            if(!func_75135_a(s,1,37,true)) return null;
        } else {
            if(tile.busy() || !MatrixTile.isOrb(s) || tile.getControllerSlot()!=null || !func_75135_a(s,0,1,false))return null;
        }
        if(s.field_77994_a<=0)slot.func_75215_d(null);else slot.func_75218_e();
        slot.func_82870_a(p,s);
        return before;
    }
    private int[] values(){
        tile.syncResearch();
        boolean on=tile.getBaseMetaTileEntity().isAllowedToWork();
        MatrixTile.State status=tile.mMachine && !on && !tile.busy()?MatrixTile.State.OFF:tile.state;
        return faults.append(status.ordinal(),tile.limit,Math.max(0,tile.mMaxProgresstime-tile.mProgresstime),tile.mMaxProgresstime,tile.count,tile.required,tile.balance,Ritual.risk,tile.levels[0],tile.levels[1],tile.buses,tile.stock, (tile.mMachine?1:0)|(on?2:0),checks,Ritual.startingLP,Ritual.unitLP);
    }
    int risk=Ritual.risk,startLP,unitLP;
    private void send(ICrafting listener,int i,int value){
        listener.func_71112_a(this,i*2,value&65535);
        listener.func_71112_a(this,i*2+1,value>>>16);
    }
    @Override public void func_75132_a(ICrafting player){
        tile.refreshBalance();
        super.func_75132_a(player);
        int[] current=values();
        for(int i=0;i<current.length;i++)send(player,i,current[i]);
    }
    @Override public void func_75142_b(){
        super.func_75142_b();
        if(field_75149_d.isEmpty())return;
        if(refresh++%20==0)tile.refreshBalance();
        int[] current=values();
        for(int i=0;i<current.length;i++) if(previous[i]!=current[i]){
            for(Object listener:field_75149_d)send((ICrafting)listener,i,current[i]);
            previous[i]=current[i];
        }
    }
    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int id,int value){
        int i=id/2;
        if(id%2==0){previous[i]=value&65535;return;}
        int v=(previous[i]&65535)|(value<<16);
        previous[i]=v;
        if(i>=OFFSET){
            faults.data[i-OFFSET]=v;
            if(i==OFFSET+FaultList.SIZE-1 && v!=0)FaultOverlay.show(faults);
            return;
        }
        switch(i){
            case 0:tile.state=MatrixTile.State.values()[v];break;
            case 1:tile.limit=v;break;
            case 2:tile.remaining=v;break;
            case 3:tile.total=v;break;
            case 4:tile.count=v;break;
            case 5:tile.required=v;break;
            case 6:tile.balance=v;break;
            case 7:risk=v;break;
            case 8:case 9:tile.levels[i-8]=v;break;
            case 10:tile.buses=v;break;
            case 11:tile.stock=v;break;
            case 12:formed=(v&1)!=0;enabled=(v&2)!=0;break;
            case 14:startLP=v;break;
            case 15:unitLP=v;break;
            case 13:if(v!=checks)checkedUntil=System.currentTimeMillis()+1400;checks=v;break;
        }
    }
}
