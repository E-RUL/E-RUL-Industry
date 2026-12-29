package com.erul.industry;

import com.erul.industry.nac.ResearchPayment;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;

final class ResearchMenu extends Container {
    static final int TAB = 170, INSPECT = 190, CHECK = 220, ENABLE = 221, DISABLE = 222, FOLLOW = 223;
    private final EntityPlayer player;
    private final ResearchHub hub;
    private final IGregTechTileEntity base;
    private final ResearchData.Team team;
    private final FaultList faults = new FaultList();
    private static final int OFFSET = 15;
    private final int[] sent = new int[OFFSET+FaultList.SIZE];
    final List<ResearchNode> nodes = new ArrayList<>();
    final int[] stock = new int[4];
    ResearchNode selected;
    ItemStack[] cost;
    int done, ready, active=-1, progress, rate, state, flags;
    long points;
    private int refresh;
    private long nextCheck;

    ResearchMenu(EntityPlayer player,ResearchHub hub) {
        this.player=player;
        this.hub=hub;
        base=hub.getBaseMetaTileEntity();
        team=ResearchHub.authorized(base,player) ? ResearchHub.team(base) : null;
        for (int i=0;i<36;i++) func_75146_a(new Slot(player.field_71071_by,i<27?9+i:i-27,
            14+18*(i%9),130+18*(i/9)+(i>=27?4:0)));
        Arrays.fill(sent,Integer.MIN_VALUE);
        open(team!=null && team.active>=0 ? ResearchNode.of(team.active).page : 0);
        if (team!=null && team.active>=0) select(ResearchNode.of(team.active));
    }

    @Override public boolean func_75145_c(EntityPlayer viewer) {
        return player==viewer && base!=null && base.getMetaTileEntity()==hub && player.field_70170_p==base.getWorld()
            && (base.isClientSide() || team!=null && ResearchHub.authorized(base,player) && ResearchHub.team(base)==team);
    }
    @Override public ItemStack func_82846_b(EntityPlayer viewer,int i) {
        if (!func_75145_c(viewer) || i<0 || i>=36) return null;
        Slot from=func_75139_a(i);
        if (!from.func_75216_d()) return null;
        ItemStack stack=from.func_75211_c(),copy=stack.func_77946_l();
        if (!func_75135_a(stack,i<27?27:0,i<27?36:27,false)) return null;
        if (stack.field_77994_a==0) from.func_75215_d(null);
        else from.func_75218_e();
        return copy;
    }

    private boolean open(int page) {
        List<ResearchNode> visible=new ArrayList<>();
        for (int id=ResearchNode.START[page];id<ResearchNode.START[page+1];id++) {
            ResearchNode n=ResearchNode.of(id);
            if (n.visible()) visible.add(n);
        }
        if (visible.isEmpty()) return false;
        nodes.clear();
        nodes.addAll(visible);
        select(nodes.get(0));
        return true;
    }

    private void select(ResearchNode n) {
        selected=n;
        cost=n.cost();
        Arrays.fill(stock,0);
        Arrays.fill(sent,1,OFFSET,Integer.MIN_VALUE);
        refresh=0;
    }
    boolean done(ResearchNode n) { return (done & (1<<n.index))!=0; }
    boolean ready(ResearchNode n) { return (ready & (1<<n.index))!=0; }
    boolean stocked() {
        if (cost.length==0 || points<selected.points) return false;
        for (int i=0;i<cost.length;i++) if (cost[i]==null || stock[i]<cost[i].field_77994_a) return false;
        return true;
    }

    @Override public boolean func_75140_a(EntityPlayer viewer,int action) {
        if (team==null || viewer.field_71070_bA!=this || !func_75145_c(viewer)) return false;
        action &= 255;
        if (action==CHECK || action==ENABLE) {
            long tick=base.getWorld().func_82737_E();
            if (tick<nextCheck) return false;
            nextCheck=tick+10;
            faults.reset();
            boolean valid=hub.inspect(faults);
            if (valid && action==ENABLE) base.enableWorking();
            return true;
        }
        if (action==DISABLE) { base.disableWorking(); return true; }
        if (action==FOLLOW && team.active>=0) {
            ResearchNode n=ResearchNode.of(team.active);
            if (!n.visible() || !open(n.page)) return false;
            select(n);
            return true;
        }
        if (action>=TAB && action<TAB+ResearchNode.START.length-1) return open(action-TAB);
        if (action>=INSPECT && action<INSPECT+21) {
            for (ResearchNode n:nodes) if (n.index==action-INSPECT) { select(n); return true; }
        }
        if (action!=selected.id || viewer.field_71071_by.func_70445_o()!=null || !hub.mMachine
                || !base.isAllowedToWork() || !hub.checkStructure(true,base)) return false;
        String issue=team.start(selected,player);
        refresh=0;
        if (issue!=null) player.func_145747_a(new ChatComponentText(issue));
        return issue==null;
    }

    @Override public void func_75142_b() {
        super.func_75142_b();
        if (field_75149_d.isEmpty() || team==null || !func_75145_c(player)) return;
        int finished=0, available=0;
        for (ResearchNode n:nodes) {
            if (n.done(team)) finished|=1<<n.index;
            else if (n.eligible(team)) available|=1<<n.index;
        }
        if (refresh--<=0) {
            refresh=19;
            long[] counts=ResearchPayment.preview(player,cost);
            for (int i=0;i<cost.length;i++) stock[i]=(int)Math.min(Integer.MAX_VALUE,counts[i]);
        }
        long balance=team.nac.balance();
        int[] values=faults.append(selected.id,finished,available,(int)balance,(int)(balance>>>32),
            stock[0],stock[1],stock[2],stock[3],team.active,team.progress,hub.received,hub.status(),
            (hub.mMachine?1:0)|(base.isAllowedToWork()?2:0),0);
        for (int i=0;i<values.length;i++) if (sent[i]!=values[i]) {
            for (Object obj:field_75149_d) {
                ICrafting listener=(ICrafting)obj;
                listener.func_71112_a(this,i*2,values[i]&65535);
                listener.func_71112_a(this,i*2+1,values[i]>>>16);
            }
            sent[i]=values[i];
        }
    }

    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int id,int value) {
        int i=id/2;
        if (i<0 || i>=sent.length) return;
        if ((id&1)==0) { sent[i]=value&65535; return; }
        int v=sent[i]|(value<<16);
        if (i==0 && v>=0 && v<ResearchNode.END) {
            ResearchNode n=ResearchNode.of(v);
            if (selected.page!=n.page) open(n.page);
            select(n);
        } else if (i==1) done=v;
        else if (i==2) ready=v;
        else if (i==3) points=(points&0xffffffff00000000L)|(v&0xffffffffL);
        else if (i==4) points=(points&0xffffffffL)|((long)v<<32);
        else if (i>=5 && i<9) stock[i-5]=v;
        else if (i==9) active=v;
        else if (i==10) progress=v;
        else if (i==11) rate=v;
        else if (i==12) state=v;
        else if (i==13) flags=v;
        else if (i>=OFFSET) {
            faults.data[i-OFFSET]=v;
            if (i==sent.length-1 && v!=0) FaultOverlay.show(faults);
        }
    }
}
