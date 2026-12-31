package com.erul.industry;

import static com.erul.industry.MagicMenu.*;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.awt.Color;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
final class MagicScreen extends IndustryScreen {
    private final MagicMenu menu;
    private final int[] data;
    private final int type;

    MagicScreen(MagicMenu menu) {
        super(menu,0);
        this.menu = menu;
        type = menu.hatch.type;
        data = menu.data;
    }
    @Override int theme() { return 2; }
    @Override boolean crestVisible() { return false; }
    @Override boolean meterVisible() { return false; }
    @Override void snapshot() { for (int n : data) key(n); }
    @Override void layout() {
        slot(36,185,I+5);
        if (type==2) slot(37,185,I+40);
    }
    @Override void palette() {
        super.palette();
        paper = new Color(0x111521);
        face = new Color(0x202637);
        ink = new Color(0xeaf2f7);
        soft = new Color(0xb6c4d8);
        edge = new Color(0x434f65);
        tint = gold = new Color(type==0 ? 0xc8a4ff : type==1 ? 0xff8490 : 0x69e2d8);
    }
    @Override void content() {
        Sigil.brand(g,22,15,mode,ink,tint);
        effectLabel(MagicHatch.NAME[type], type==0 ? IndustryInk.ARCANA : type==1 ? IndustryInk.FAULT : IndustryInk.DEEP,41,15,67,12);
        boolean charging = (data[FLAGS]&1)!=0;
        if (type!=1) {
            String status = (data[FLAGS]&2)!=0 ? "采集异常，已停机" : (data[FLAGS]&4)==0 ? "仓室已停用" : charging ? "采集中" : "采集关闭";
            label(status,114,15,109,9,soft,2);
            button(232,7,73,17,charging?"停止采集":"开启采集",()->send(charging?STOP:START),charging);
        }
        fill(tint,11,29,294,1);
        if (type==0) {
            relic(0,"阿卡西记录","配方源质",1);
            if (MagicWorks.loaded(0)) aspects();
            else text("未加载神秘时代",15,58,240,red);
            label("先用 Vis，缺额以同种原始源质补足，每点 1 单位",13,H-14,290,8.6,soft,0);
            tooltip("阿卡西记录只免配方源质。补足 Vis 的源质仍按整批扣除。",182,I,122,28);
        } else if (type==1) {
            relic(0,"绑定气血宝珠","LP",2);
            label("灵魂网络",14,49,128,10,soft,0);
            label(data[TIER]>0 ? data[TIER]+" 阶宝珠" : MagicWorks.loaded(1) ? "等待绑定宝珠" : "未加载血魔法",150,49,151,10,gold,2);
            card(12,66,292,40,face,edge);
            label(data[TIER]>0 ? num(data[LP])+" LP" : "—",21,86,273,16,ink,1);
            text("按配方检查宝珠等级。阿蒙克气血宝珠免 LP。",14,H-14,285,soft);
        } else {
            relic(0,"永恒魔力池 / 阿斯加德蒲公英","魔力",4);
            relic(1,"无限之蛋","祭坛能量",8);
            gauge("Mana",data[MANA],200000000,44);
            gauge("祭坛能量",data[ALTAR],1000000,86);
            text("正面接魔力池或巫术祭坛。两件常驻物可分别取回。",14,H-14,285,soft);
        }
    }
    private void relic(int slot,String name,String cost,int mask) {
        int y = I+4+35*slot;
        card(184,y,18,18,face,tint);
        label(name,207,y+4,97,8.4,ink,0);
        boolean free = (data[MASK]&mask)!=0;
        label(cost+(free?"免耗":"按量扣除"),207,y+15,97,7.6,free?gold:soft,0);
    }
    private void gauge(String title,int amount,int capacity,int y) {
        text(title,15,y,77,ink);
        label(num(amount)+"  /  "+num(capacity),93,y,207,10,gold,2);
        fill(edge,15,y+11,285,4);
        fill(tint,15,y+11,(int)(285L*amount/capacity),4);
    }
    private void aspects() {
        String[] state = {"未加载神秘能源","离线或缺频道","无提取权限","已连接"};
        text("源质    本仓 / ME",12,40,108,ink);
        label("ME "+state[data[ME]],114,40,99,8.3,data[ME]==3?gold:soft,2);
        btn(220,33,18,14,"‹",data[PAGE]>0 ? ()->send(PREV) : null);
        label((data[PAGE]+1)+" / "+Math.max(1,data[PAGES]),239,40,46,8,soft,1);
        btn(287,33,18,14,"›",data[PAGE]+1<data[PAGES] ? ()->send(NEXT) : null);
        int split = 50+(I-54)*2/3;
        for (int k=0;k<PER;k++) {
            int row=ROW+k*STRIDE, x=12+k%3*99, y=49+k/3*((split-49)/2);
            String tag=menu.tag(row);
            if (!tag.isEmpty()) {
                aspect(tag,x,y);
                String value=num(data[row])+" / "+(data[ME]==3 ? num(data[row+1]) : "—");
                label(value,x+18,y+8,77,8.1,ink,0);
                tooltip(MagicCost.aspectName(tag)+"  本仓 "+num(data[row])+" / 65,536\nME 可用 "+num(data[row+1]),x,y,96,17);
            }
        }
        text("Vis",13,split+9,22,gold);
        for (int k=0;k<6;k++) {
            int x=36+45*k;
            aspect(ELEMENTS[k],x,split+1);
            String amount=java.math.BigDecimal.valueOf(data[VIS+k],2).stripTrailingZeros().toPlainString();
            label(amount,x+16,split+9,28,8,ink,1);
            tooltip(MagicCost.aspectName(ELEMENTS[k])+"  "+amount+" / 10,000 Vis",x,split,44,18);
        }
    }
    private void aspect(String tag,int x,int y) {
        overlay(()->{
            thaumcraft.api.aspects.Aspect a = thaumcraft.api.aspects.Aspect.getAspect(tag);
            if (a==null) return;
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT|GL11.GL_TEXTURE_BIT);
            try { thaumcraft.client.lib.UtilsFX.drawTag(x,y,a,0,0,0); }
            finally { GL11.glPopAttrib(); }
        });
    }
}
