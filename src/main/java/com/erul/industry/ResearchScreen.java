package com.erul.industry;

import java.awt.BasicStroke;
import java.awt.Color;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;

/** A fixed native inventory and a scalable research diagram. Hover text carries full stage names. */
final class ResearchScreen extends IndustryScreen {
    private final ResearchMenu menu;
    private int armed = -1;
    private long until;

    ResearchScreen(ResearchMenu menu) { super(menu,0); this.menu = menu; }
    @Override int theme() { return 2; }
    @Override boolean meterVisible() { return false; }
    @Override boolean crestVisible() { return false; }
    @Override void palette() {
        paper = new Color(0x101b25);
        face = new Color(0x1b2c3d);
        edge = new Color(0x40566b);
        ink = new Color(0xeaf4ff);
        soft = new Color(0xacc3d6);
        gold = new Color(0xffcf83);
        tint = new Color(0x70dfcf);
        red = new Color(0xff948a);
    }
    private int chart=-1, panX, panY, anchorX, anchorY, startX, startY, width, height;
    private double scale=1;
    private boolean dragging;
    private static final int X=11, Y=48, WIDE=185;
    private final int[] col=new int[22],row=new int[22];

    private void navigate(int action) { armed=-1; send(action); }
    private int depth(ResearchNode n) {
        int level=0;
        for (int p:n.parents) level=Math.max(level,1+depth(ResearchNode.of(ResearchNode.START[n.page]+p)));
        return level;
    }

    private void layoutTree() {
        int p=menu.selected.page;
        if (p==chart) return;
        chart=p;
        int[] rows=new int[22];
        width=height=0;
        for (ResearchNode n:menu.nodes) {
            int i=n.index, c=depth(n), r=rows[c]++;
            if (p>=3 && p<9) { c=i%4; r=i/4; }
            else if (p==0) r=i>=9?1:i%3;
            else if (p==14) {
                int[] y={0,0,0,1, 2,2,2, 3,3,3,4,4,4,3,5,5, 6,6,7,7,8};
                r=y[i];
                if (i==9) c=3;
                if (i==12) c=3;
                if (i==13) c=4;
            }
            col[i]=c; row[i]=r;
            width=Math.max(width,c+1);
            height=Math.max(height,r+1);
        }
        scale=Math.max(.68, Math.min(1.1, Math.min((WIDE-4)/(62.0*width),(I-Y-9)/(24.0*height))));
        panX=panY=0;
        focus();
    }

    private void focus() {
        int i=menu.selected.index;
        panX=WIDE/2-(int)((col[i]+.5)*62*scale);
        panY=(I-Y-7)/2-(int)((row[i]+.5)*24*scale);
        clamp();
    }
    private int bound(int pos,int length,int size) {
        return size<length ? (length-size)/2 : Math.max(length-size,Math.min(0,pos));
    }
    private void clamp() {
        panX=bound(panX,WIDE,(int)Math.ceil(width*62*scale));
        panY=bound(panY,I-Y-7,(int)Math.ceil(height*24*scale));
    }
    private boolean inside() { return over(X,Y,WIDE,I-Y-7); }
    @Override public void func_146274_d() {
        int wheel=org.lwjgl.input.Mouse.getEventDWheel();
        if (inside() && wheel!=0) {
            double next=Math.max(.62,Math.min(1.9,scale*(wheel>0?1.15:1/1.15)));
            panX=mx-X-(int)Math.round((mx-X-panX)*next/scale);
            panY=my-Y-(int)Math.round((my-Y-panY)*next/scale);
            scale=next;
            clamp();
        } else super.func_146274_d();
    }
    // Inventory and cost rows are in unscaled GUI coordinates. Zoom applies to the diagram only.
    private static final int MATERIAL_X = 184;
    static int materialIndex(int x, int y, int inventoryY, int size) {
        int dy = y - inventoryY - 1;
        if (x < MATERIAL_X || x >= MATERIAL_X + 16 || dy < 0 || dy % 18 >= 16) return -1;
        int row = dy / 18;
        return row < size ? row : -1;
    }

    private ItemStack materialAt(int x, int y) {
        int index = materialIndex(x - field_147003_i, y - field_147009_r, I, menu.cost.length);
        if (index < 0 || menu.cost[index] == null) return null;
        ItemStack copy = menu.cost[index].func_77946_l();
        copy.field_77994_a = 1;
        return copy;
    }

    // NEI's normal R/U bindings (including remapped keys) query this stack.
    static void register() {
        codechicken.nei.guihook.GuiContainerManager.addObjectHandler(new codechicken.nei.guihook.IContainerObjectHandler() {
            @Override public ItemStack getStackUnderMouse(GuiContainer gui, int x, int y) {
                return gui instanceof ResearchScreen ? ((ResearchScreen)gui).materialAt(x, y) : null;
            }
            @Override public boolean shouldShowTooltip(GuiContainer gui) {
                if (!(gui instanceof ResearchScreen)) return true;
                ResearchScreen r = (ResearchScreen)gui;
                // IndustryScreen.icon already draws the material's real item tooltip.
                return materialIndex(r.mx, r.my, r.I, r.menu.cost.length) < 0;
            }
            @Override public boolean objectUnderMouse(GuiContainer gui, int x, int y) { return false; }
            @Override public void guiTick(GuiContainer gui) {}
            @Override public void refresh(GuiContainer gui) {}
            @Override public void load(GuiContainer gui) {}
        });
    }

    @Override public void func_146281_b() {
        dragging = false;
        armed = -1;
        super.func_146281_b();
    }

    @Override protected void func_73864_a(int x,int y,int mouse) {
        mx=x-field_147003_i; my=y-field_147009_r;
        boolean empty = field_146297_k.field_71439_g.field_71071_by.func_70445_o()==null;
        if (empty && (mouse == 0 || mouse == 1)) {
            ItemStack material = materialAt(x, y);
            if (material != null) {
                dragging = false;
                armed = -1;
                if (mouse == 0) codechicken.nei.recipe.GuiCraftingRecipe.openRecipeGui("item", material);
                else codechicken.nei.recipe.GuiUsageRecipe.openRecipeGui("item", material);
                return;
            }
        }
        if (inside() && mouse==0 && empty) {
            dragging=true;
            anchorX=x; anchorY=y; startX=panX; startY=panY;
            return;
        }
        super.func_73864_a(x,y,mouse);
    }
    @Override protected void func_146273_a(int x,int y,int button,long elapsed) {
        if (dragging) {
            panX=startX+x-anchorX; panY=startY+y-anchorY;
            clamp();
        } else super.func_146273_a(x,y,button,elapsed);
    }
    @Override protected void func_146286_b(int x,int y,int button) {
        if (!dragging) { super.func_146286_b(x,y,button); return; }
        dragging=false;
        mx=x-field_147003_i; my=y-field_147009_r;
        if (!inside() || Math.abs(x-anchorX)+Math.abs(y-anchorY)>3) return;
        for (ResearchNode n:menu.nodes) if (over(left(n.index),top(n.index),boxWidth(),boxHeight())) {
            navigate(ResearchMenu.INSPECT+n.index);
            return;
        }
    }
    private int left(int i) { return X+panX+(int)((col[i]*62+4)*scale); }
    private int top(int i) { return Y+panY+(int)((row[i]*24+2)*scale); }
    private int boxWidth() { return (int)(54*scale); }
    private int boxHeight() { return (int)(20*scale); }

    @Override void snapshot() {
        layoutTree();
        if (armed!=menu.selected.id || !menu.stocked() || !menu.ready(menu.selected)
                || System.currentTimeMillis()>until || menu.active>=0) armed=-1;
        key(armed); key(menu.selected.id); key(menu.done); key(menu.ready); key(menu.points);
        key(menu.state); key(menu.flags); key(menu.rate); key(menu.active);
        key(menu.progress/100); key(panX); key(panY); key(Double.doubleToLongBits(scale));
        for (int n:menu.stock) key(n);
    }

    private void header(int p) {
        int tab=p<9?p:p-6;
        Sigil.brand(g,20,15,mode,ink,gold);
        effectLabel("联合研发中心", IndustryInk.RESEARCH, 35, 15, 82, 10);
        if (tab>=3) {
            button(121,7,32,16,"性能",()->navigate(ResearchMenu.TAB+tab),p<9);
            button(155,7,32,16,"工艺",()->navigate(ResearchMenu.TAB+tab+6),p>=9);
        } else label(p==0?"科研点 "+num(menu.points):"全队共享",120,15,66,8.6,gold,1);
        btn(191,7,35,16,"检测",()->send(ResearchMenu.CHECK));
        boolean enabled=(menu.flags&2)!=0;
        btn(228,7,36,16,enabled?"暂停":"启动",()->send(enabled?ResearchMenu.DISABLE:ResearchMenu.ENABLE));
        btn(266,7,38,16,"定位",()->{ focus(); if (menu.active>=0) navigate(ResearchMenu.FOLLOW); });
        tooltip("拖动研究树  滚轮缩放\n定位当前课题或选中的节点",266,7,38,16);
        for (int i=0;i<9;i++) {
            final int k=i;
            int x=11+i*295/9;
            button(x,27,11+(i+1)*295/9-x-2,16,ResearchNode.TABS[i],()->navigate(ResearchMenu.TAB+k),tab==i);
            if(i==2) tooltip("ME 超集成样板总成",x,27,11+(i+1)*295/9-x-2,16);
            if(i>=3) tooltip(net.minecraft.util.StatCollector.func_74838_a("gt.blockmachines.erulindustry."
                +MegaLayout.Kind.values()[i-3].key+".name"), x,27,11+(i+1)*295/9-x-2,16);
        }
    }
    private String state(ResearchNode n) {
        if (menu.done(n)) return "已完成";
        if (menu.active==n.id) return "研究中";
        if (menu.ready(n)) return "可研发";
        StringBuilder missing=new StringBuilder();
        for (int i:n.parents) {
            ResearchNode p=ResearchNode.of(ResearchNode.START[n.page]+i);
            if (!menu.done(p) && p.visible()) {
                if (missing.length()>0) missing.append("、");
                missing.append(p.name);
            }
        }
        return missing.length() == 0 ? "等待同步" : "前置  "+missing;
    }
    private void diagram() {
        java.awt.Shape saved=g.getClip();
        int h=I-Y-7;
        g.clipRect(X,Y,WIDE,h);
        fill(mix(paper,edge,.12f),X,Y,WIDE,h);
        int w=boxWidth(), b=boxHeight();
        g.setStroke(new BasicStroke(1f));
        for (ResearchNode n:menu.nodes) for (int parent:n.parents) {
            ResearchNode source=ResearchNode.of(ResearchNode.START[n.page]+parent);
            if (!source.visible()) continue;
            int x1=left(parent)+w,y1=top(parent)+b/2,x2=left(n.index),y2=top(n.index)+b/2;
            g.setColor(menu.done(source)?gold:edge);
            if (x2<x1) {
                int mid=left(parent)+w/2;
                g.drawLine(mid,y1,mid,y2);
            } else {
                int mid=x1+(x2-x1)/2;
                g.drawPolyline(new int[]{x1,mid,mid,x2},new int[]{y1,y1,y2,y2},4);
            }
        }
        for (ResearchNode n:menu.nodes) {
            int x=left(n.index),y=top(n.index);
            Color mark=menu.active==n.id?new Color(0x92c6ff):menu.done(n)?tint:menu.ready(n)?gold:soft;
            card(x,y,w,b,mix(face,mark,n==menu.selected?.32f:.08f),n==menu.selected?ink:mark);
            fill(mark,x+1,y+2,2,b-4);
            label(n.name,x+4,y+b/2,w-6,Math.min(12,9*scale),mark,1);
            if (inside()) tooltip(n.name+"  "+state(n)+"\n"+n.description()+"\n"+num(n.work)+" CWU",
                Math.max(x,X),Math.max(y,Y),Math.min(x+w,X+WIDE)-Math.max(x,X),Math.min(y+b,Y+h)-Math.max(y,Y));
        }
        g.setClip(saved);
    }

    @Override void content() {
        fill(paper,5,5,W-10,I-12);
        ResearchNode n=menu.selected;
        header(n.page);
        diagram();
        int step=(I-Y-9)/6;
        label(n.name,200,Y+step/2,104,10,ink,1);
        label(n.description(),200,Y+step*3/2,104,8.5,gold,1);
        label(state(n),200,Y+step*5/2,104,8.4,menu.done(n)?tint:soft,1);
        label("总量 "+num(n.work)+" CWU",200,Y+step*7/2,104,8.5,ink,1);
        label(n.points>0 ? "科研点 "+num(menu.points)+" / "+num(n.points) : "UV  491,520 EU/t",
            200,Y+step*9/2,104,8.5,n.points>menu.points?red:soft,1);
        String running=ResearchHub.STATUS[menu.state];
        if (menu.active>=0) {
            ResearchNode job=ResearchNode.of(menu.active);
            int completed=(int)(100L*menu.progress/job.work);
            running=running+" "+completed+"%  "+num(menu.rate)+" CWU/t";
            fill(edge,201,I-10,103,2);
            fill(tint,201,I-10,completed*103/100,2);
            tooltip(job.name+"  "+num(menu.progress)+" / "+num(job.work)+" CWU",199,Y+5*step,106,step);
        }
        label(running,200,Y+step*11/2,104,8.5,tint,1);
        card(181,I-1,124,76,face,edge);
        for (int i=0;i<menu.cost.length;i++) {
            ItemStack material=menu.cost[i];
            int y=I+1+i*18;
            int need=material.field_77994_a, have=menu.stock[i];
            ItemStack icon=material.func_77946_l();
            icon.field_77994_a=1;
            icon(icon,MATERIAL_X,y);
            label(material.func_82833_r(),203,y+4,98,8,ink,0);
            label(have+" / "+need+"  缺 "+Math.max(0,need-have),203,y+12,98,7.7,have>=need?tint:red,0);
        }
        boolean allowed=menu.flags==3 && menu.active<0 && menu.ready(n) && menu.stocked();
        String action=menu.done(n)?"已完成":menu.active>=0?"团队研究中":menu.flags!=3?ResearchHub.STATUS[menu.state]:
            !menu.ready(n)?"需前置研究":menu.points<n.points?"科研点不足":!menu.stocked()?"材料不足":armed==n.id?"确认交付":"支付并研发";
        label(armed>=0?"再次点击确认消耗所列材料":"背包及 AE 物品盘供料  拖动浏览，滚轮缩放",11,H-14,196,8,soft,0);
        button(211,H-22,93,16,action,allowed?()->{
            if (armed==n.id && System.currentTimeMillis()<=until) navigate(n.id);
            else { armed=n.id; until=System.currentTimeMillis()+5000; }
        }:null,allowed);
    }
}
