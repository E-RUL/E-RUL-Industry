package com.erul.industry;

import net.minecraft.client.gui.GuiScreen;

final class Heatmap extends GuiScreen {
    private static final int[] COLORS={0xff141621,0xff294774,0xff4654af,0xff8545bf,0xffb2335d,0xfff55054,0xfff2dfff};
    private final YaziSignal data;
    Heatmap(YaziSignal data) { this.data=data; }
    @Override public boolean func_73868_f() { return false; }
    @Override public void func_73863_a(int mouseX,int mouseY,float partial) {
        func_146276_q_();
        int size=Math.min(22,Math.max(8,Math.min((field_146294_l-134)/9,(field_146295_m-56)/9)));
        int x=(field_146294_l-9*size-96)/2, y=(field_146295_m-9*size)/2;
        func_73734_a(x-11,y-24,x+9*size+113,y+9*size+25,0xee0c0c15);
        func_73731_b(field_146289_q,"自由亚子 · 区块浓度      + 所在区块   ↑ 北",x,y-16,0xffe7d7ff);
        int hover=40;
        for (int i=0;i<81;i++) {
            int u=x+(i%9)*size,v=y+(i/9)*size;
            if (mouseX>=u && mouseX<u+size && mouseY>=v && mouseY<v+size) {
                hover=i; func_73734_a(u-1,v-1,u+size,v+size,0xffffffff);
            }
            func_73734_a(u,v,u+size-1,v+size-1,COLORS[Dosimeter.level(data.values[i])]);
            if (i==40) func_73732_a(field_146289_q,"+",u+size/2,v+size/2-4,0xffffcc58);
        }
        for (int i=0;i<COLORS.length;i++) {
            int u=x+9*size+9,v=y+i*size;
            func_73734_a(u,v,u+9,v+9,COLORS[i]);
            func_73731_b(field_146289_q,Dosimeter.LEVEL[i]+" ≥ "+Dosimeter.THRESHOLD[i],u+13,v,0xffede9fe);
        }
        long amount=data.values[hover];
        func_73731_b(field_146289_q,"["+(data.x+hover%9-4)+", "+(data.z+hover/9-4)+"]  "+amount+" 点 · "+Dosimeter.LEVEL[Dosimeter.level(amount)],x,y+9*size+7,0xffffddad);
    }
}
