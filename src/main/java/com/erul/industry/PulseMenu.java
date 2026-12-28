package com.erul.industry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

public final class PulseMenu extends Container {
    final PulseTile tile;
    final StabilizerTile pod;
    final FaultList errors=new FaultList();
    static final int N=34;
    final int[] values=new int[N+FaultList.SIZE];
    private long expiry,nextCheck;
    private String armed="",reset="";
    private EntityPlayer viewer;
    public PulseMenu(PulseTile t){tile=t;pod=null;}
    public PulseMenu(StabilizerTile t){pod=t;tile=null;}
    private IGregTechTileEntity base(){return pod==null?tile.getBaseMetaTileEntity():pod.getBaseMetaTileEntity();}
    private RiftLedger.Rift currentRift(){return pod==null?tile.rift():pod.bound();}
    @Override public boolean func_75145_c(EntityPlayer p){
        IGregTechTileEntity b=base();
        return b!=null && b.getMetaTileEntity()==(pod==null?tile:pod) && (pod==null?tile.isValid():pod.isValid()) && b.getWorld()==p.field_70170_p
            && p.func_70092_e(b.getXCoord()+.5,b.getYCoord()+.5,b.getZCoord()+.5)<=64;
    }
    @Override public boolean func_75140_a(EntityPlayer p,int op){
        if(!func_75145_c(p)||p.field_70170_p.field_72995_K || p.field_71070_bA!=this)return false;
        IGregTechTileEntity b=base();
        if(op==14 && tile!=null){
            errors.reset();
            for(int i=0;i<RiftControl.SOCKETS;i++){
                int x=tile.x()+RiftControl.x(i,tile.rotation());
                int z=tile.z()+RiftControl.z(i,tile.rotation());
                errors.mark(4,x,tile.y(),z);
            }
            return true;
        }
        if(op==12 || op==13 || op==15 || op==16){
            RiftLedger.Rift r=currentRift();
            if(r==null || !r.opened() || r.terminal || r.closing>0)return false;
            int step=op<=13?5:1;
            r.target=Math.max(1,Math.min(100,r.target+(op==12 || op==15?-step:step)));
            RiftLedger.get(b.getWorld()).func_76185_a();return true;
        }
        long now=b.getWorld().func_82737_E();
        if(op==7 && pod!=null){
            if(now<nextCheck)return false;
            nextCheck=now+40;errors.reset();pod.inspect(errors);return true;
        }
        if(pod!=null){
            if(op!=8)return false;
            if(b.isAllowedToWork())b.disableWorking();else b.enableWorking();return true;
        }

        boolean resetValid=expiry>now;String selected=reset;reset="";
        boolean confirm=expiry>now && armed.equals(tile.token());
        expiry=0;armed="";
        if(op==10 && tile.testOwner(p,tile.rift())){reset=tile.token();expiry=now+200;return true;}
        if(op==11)return !selected.isEmpty() && resetValid && tile.clearTest(p,selected);
        if(op==7){
            if(now<tile.nextCheck)return false;
            tile.nextCheck=now+40;errors.reset();tile.inspect(errors);return true;
        }
        if(op==8){if(b.isAllowedToWork())b.disableWorking();else b.enableWorking();return true;}
        if(op==9)return true;
        if(op==4 && tile.phase==PulseTile.READY && b.isAllowedToWork() && tile.mMachine && tile.verifyTarget()){
            expiry=now+300;armed=tile.token();return true;
        }
        if(op==5){
            if(!confirm || !tile.command(5))return false;
            if(p.field_71075_bZ.field_75098_d && p.func_70003_b(2,"erulpulse"))
                tile.rift().tester=p.func_110124_au().toString();
            if(p instanceof net.minecraft.entity.player.EntityPlayerMP)((net.minecraft.entity.player.EntityPlayerMP)p).func_71053_j();
            return true;
        }
        return tile.command(op);
    }
    private int[] current(){
        RiftLedger.Rift r=currentRift();
        IGregTechTileEntity b=base();
        boolean main=pod==null;
        int x=main?tile.x():r==null?b.getXCoord():r.x;
        int y=b.getYCoord(),z=main?tile.z():r==null?b.getZCoord():r.z;
        int rotation=r!=null?r.rotation:main?tile.rotation():0;
        long eu=main?tile.eu:0;
        int flags=r!=null?r.links:main?tile.ports:0;
        double pressure=r==null?0:RiftControl.pressure(r.clock);
        return errors.append((main?tile.mMachine:pod.mMachine)?1:0,b.isAllowedToWork()?1:0,main?tile.phase:0,
            main?tile.steps:0,(int)eu,(int)(eu>>>32),main?(int)tile.rate:0,main?tile.problem:errors.count>0?1:0,x,y,z,
            flags,r==null?-1:r.age,r==null?0:r.loss,main && expiry>b.getWorld().func_82737_E()?(reset.isEmpty()?1:2):0,
            r==null?0:r.power,b.getWorld().field_73011_w.field_76574_g,errors.count,r!=null && r.terminal?1:0,
            main && viewer!=null && tile.testOwner(viewer,r)?1:0,rotation,r==null?0:r.target,(int)(pressure*1000),
            r!=null && RiftControl.pressure(r.clock+1)>pressure?1:0,r==null?0:r.draw,r==null?0:r.paid,
            r==null?0:r.required(),r==null?0:r.closing,r==null?0:r.load,
            main?0:pod.drawn(),r==null?0:r.outage,(r==null || r.warm>RiftControl.RECHECK)?1:0,
            r==null?0:(int)r.escapeLimit(),r==null?0:r.projectedRadius());
    }
    private void send(ICrafting l,int i,int v){l.func_71112_a(this,i*2,v&65535);l.func_71112_a(this,i*2+1,v>>>16);}
    @Override public void func_75132_a(ICrafting l){
        if(l instanceof EntityPlayer)viewer=(EntityPlayer)l;
        super.func_75132_a(l);int[] a=current();for(int i=0;i<a.length;i++)send(l,i,a[i]);
    }
    @Override public void func_75142_b(){
        super.func_75142_b();
        if(field_75149_d.isEmpty())return;
        int[] a=current();
        long now=base().getWorld().func_82737_E();
        for(int i=0;i<a.length;i++)if(a[i]!=values[i]){
            // A four-Hz instrument refresh is sufficient for slow tidal values.
            if(now%5!=0 && (i==13 || i==22 || i==23 || i==24 || i==28 || i==29 || i==30 || i==32))continue;
            for(Object l:field_75149_d)send((ICrafting)l,i,a[i]);values[i]=a[i];
        }
    }
    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int id,int v){
        int i=id/2;
        if((id&1)==0){values[i]=v&65535;return;}
        values[i]|=v<<16;
        if(i>=N){
            errors.data[i-N]=values[i];
            if(i==values.length-1 && values[i]!=0)FaultOverlay.show(errors);
        }
    }
}
