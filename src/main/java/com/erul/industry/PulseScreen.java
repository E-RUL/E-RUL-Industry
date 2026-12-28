package com.erul.industry;

import java.awt.*;
import java.awt.geom.*;
import java.util.Arrays;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.ScaledResolution;
import static org.lwjgl.opengl.GL11.*;
import static java.lang.Math.*;
import static com.erul.industry.PulseTile.*;

public final class PulseScreen extends GuiContainer {
    private static final int W=444,H=256;
    private static final PanelTexture PANEL=new PanelTexture();
    private static final int WHITE=0xe6ebf4,GOLD=0xe1b677,SOFT=0x9caabb,VIOLET=0xb8adf1,RED=0xf38a78,GREEN=0x8dd1b4;
    private static final String[] SOCKET={"状态未知","未安装","未成型","已成型","缺少能源","正常约束","设备故障"};
    private static final int[] COLORS={0x6a6286,0x50596a,0xbd8864,0x86a5cf,0xefb455,GREEN,RED};
    private final PulseMenu menu;
    private final int[] a;
    private int hover=-1,scale,port;
    private double zoom;
    private Graphics2D g;
    public PulseScreen(PulseMenu m){super(m);menu=m;a=m.values;}
    @Override public void func_73866_w_(){
        zoom=min(1,min((field_146294_l-6.)/W,(field_146295_m-6.)/H));
        field_146999_f=(int)(W*zoom);field_147000_g=(int)(H*zoom);super.func_73866_w_();
        scale=max(2,min(4,new ScaledResolution(field_146297_k,field_146297_k.field_71443_c,field_146297_k.field_71440_d).func_78325_e()));
        PANEL.invalidate();
    }
    private int hit(int x,int y){
        int u=(int)((x-field_147003_i)/zoom),v=(int)((y-field_147009_r)/zoom);
        port=-1;
        if(a[14]!=0)return v>=151&&v<175?(u>=126&&u<211?9:u>=222&&u<318?(a[14]==2?11:5):-1):-1;
        for(int i=0;i<6;i++)if(hypot(u-222-1.6*RiftControl.x(i,a[20]),v-124-1.6*RiftControl.z(i,a[20]))<9)port=i;
        if(menu.tile!=null && u>=361 && u<=426 && v>=12 && v<=31)return 14;
        if(v<219||v>=244||u<12||u>=432)return -1;
        if(a[19]==1 && u>=264 && u<348)return 10;
        if(a[12]>=PulseTiming.END || menu.pod!=null){
            if(u>=348)return 8;
            if(u>=180 && u<264)return 7;
            if(a[12]<PulseTiming.END || a[18]!=0 || a[27]!=0)return -1;
            return u<96?12:u<180?13:-1;
        }
        int op=new int[]{7,1,a[2]==CHARGE?3:2,4,8}[(u-12)/84];
        return enabled(op)?op:-1;
    }
    private boolean enabled(int op){
        if(op>=7)return true;
        if(a[0]==0||a[1]==0||a[12]>=0)return false;
        return op==1?a[2]==IDLE:op==2?a[2]==MAPPED||a[2]==PAUSE:op==3?a[2]==CHARGE:a[2]==READY;
    }
    @Override protected void func_73864_a(int x,int y,int mouse){
        int op=hit(x,y);
        if(mouse==1 && (op==12 || op==13))op+=3;
        else if(mouse!=0)return;
        if(op>0)field_146297_k.field_71442_b.func_78756_a(menu.field_75152_c,op);
    }
    @Override protected void func_146976_a(float partial,int x,int y){
        hover=hit(x,y);
        glPushAttrib(GL_ALL_ATTRIB_BITS);glPushMatrix();
        try{
            glTranslated(field_147003_i,field_147009_r,0);
            glDisable(GL_LIGHTING);glDisable(GL_DEPTH_TEST);glDisable(GL_ALPHA_TEST);glDisable(GL_CULL_FACE);glDepthMask(false);
            PANEL.update(Arrays.toString(a)+"/"+hover+"/"+port,W,H,scale,this::paint);
            PANEL.bind();glColor4f(1,1,1,1);
            glBegin(GL_QUADS);glTexCoord2f(0,0);glVertex2d(0,0);glTexCoord2f(1,0);glVertex2d(field_146999_f,0);
            glTexCoord2f(1,1);glVertex2d(field_146999_f,field_147000_g);glTexCoord2f(0,1);glVertex2d(0,field_147000_g);glEnd();
        }finally{glPopMatrix();glPopAttrib();}
    }
    private void color(int c){g.setColor(new Color(c));}
    private void box(int x,int y,int w,int h,int c){color(c);g.fillRect(x,y,w,h);}
    private void text(String t,int x,int y,float size,int c,boolean mid){
        color(c);g.setFont(IndustryScreen.FONT.deriveFont(size));g.drawString(t,mid?x-g.getFontMetrics().stringWidth(t)/2:x,y);
    }
    private void center(String t,int x,int y,float size,int c){text(t,x,y,size,c,true);}
    private void line(String key,String value,int x,int y,int c){
        text(key,x,y,7.8f,SOFT,false);text(value,x,y+13,value.length()>15?8.5f:10,c,false);
    }
    private void button(int op,String label,int x,int y,int w,int c){
        boolean live=op>=12 || enabled(op);
        box(x,y,w,22,live?hover==op?0x464650:0x303847:0x212832);box(x,y,w,1,live?c:0x414958);
        center(label,x+w/2,y+15,9,live?c:0x6f7783);
    }
    private void paint(Graphics2D p){
        g=p;g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        box(0,0,W,H,0x0a0d14);box(2,2,W-4,H-4,0x555b67);box(3,3,W-6,H-6,0x1d222c);
        box(9,9,W-18,24,0x111620);box(9,9,3,24,GOLD);box(15,36,414,1,0x674e3a);
        text(menu.pod==null?"虚能探测震爆器":"亚空间裂隙稳定器",19,26,13,WHITE,false);text(menu.pod==null?"V O I D   /   3 2":"L O C K   /   0 6",136,25,8,GOLD,false);
        center("维度 "+a[16]+"     ·     "+a[8]+"   /   "+a[9]+"   /   "+a[10],menu.tile==null?321:275,25,8.5f,SOFT);
        if(menu.tile!=null)button(14,"安装位",361,11,65,GOLD);
        for(int x:new int[]{10,313}){box(x,43,121,165,0x121720);box(x,43,121,1,0x545e70);}
        g.setPaint(new RadialGradientPaint(222,124,91,new float[]{0,1},new Color[]{new Color(0x28273e),new Color(0x10141d)}));
        g.fillRect(136,43,172,165);
        int phase=a[12]>=0?(a[12]<PulseTiming.END?SHOT:OPEN):a[2],power=phase==OPEN?a[15]:RiftLedger.count(a[11],5),unknown=RiftLedger.count(a[11],0);
        long energy=(a[4]&0xffffffffL)|((long)a[5]<<32);
        double progress=phase==SURVEY||phase==MAPPED?a[3]/(double)SCAN:phase==SHOT?a[12]/(double)PulseTiming.END:phase==OPEN?1-a[13]/1200.:energy/(double)TARGET;
        int accent=phase==SHOT?GOLD:phase==CHARGE?GOLD:VIOLET;
        if(phase==OPEN)accent=a[27]>0?VIOLET:a[13]>=960 || power==0?RED:GREEN;
        int nodes=phase==OPEN?(int)round(32*progress):phase==SURVEY||phase==CHARGE||phase==PAUSE?(int)(32*progress):phase==READY||phase==SHOT?32:0;
        text(menu.pod==null?"主环与供能":"约束舱与供能",18,58,10,GOLD,false);
        line("机械结构",a[0]==0?"未成型":a[1]==0?"已停机":"已成型",18,75,a[0]==0?RED:GREEN);
        if(phase==OPEN){
            line("空间压力",String.format(java.util.Locale.ROOT,"%.3f  %s",a[22]/1000.,a[23]==1?"↑":"↓"),18,103,VIOLET);
            line(menu.pod==null?"总约束功率  /  EU/t":"本舱功率  /  EU/t",IndustryScreen.num(menu.pod==null?a[24]:a[29]),18,131,WHITE);
            int spare=power*RiftControl.CAPACITY-a[28];
            line("总调节余量  /  EU/t",IndustryScreen.num(spare),18,159,spare<0?RED:WHITE);
            line("目标稳定度",a[21]+" %",18,187,GOLD);
        }else if(menu.pod!=null){
            line("约束目标","等待开隙",18,103,VIOLET);
            line("本舱上限 / EU/t",IndustryScreen.num(RiftControl.CAPACITY),18,131,WHITE);
            line("本舱功率 / EU/t","0",18,159,WHITE);
        }else{
            line("电容储能   /   EU",IndustryScreen.num(energy),18,103,WHITE);
            line("震爆目标   /   EU",IndustryScreen.num(TARGET),18,131,WHITE);
            line("实际输入   /   EU/t",IndustryScreen.num(a[6]),18,159,a[6]>0?GREEN:WHITE);
            line("预计剩余",phase!=CHARGE?"—":a[6]<=0?"等待供电":(long)ceil((TARGET-energy)/(20.*a[6]))+" 秒",18,187,WHITE);
        }
        text("壁垒与约束",321,58,10,GOLD,false);
        if(phase==OPEN){
            int capacity=power*RiftControl.CAPACITY;
            String percent=capacity==0?"—":String.format(java.util.Locale.ROOT,"%.1f %%",100.*a[28]/capacity);
            line("约束负载  /  总能力 EU/t",percent+"  /  "+IndustryScreen.num(capacity),321,75,VIOLET);
        }else line("中央区域",a[12]>=0?(a[12]<PulseTiming.END?"正在撕裂":"已有裂隙"):a[7]==6?"空间干涉":a[7]==3?"等待复核":a[7]==4?"目标已改变":a[3]>=SCAN?"定位完成 · 可用":phase==SURVEY?"扫描中":"尚未探测",321,75,VIOLET);
        line("接入数  /  有效约束",unknown>0?"待复核":(6-RiftLedger.count(a[11],1))+"   /   "+power,321,103,power>0?GREEN:GOLD);
        line("虚能逸出上限  /  点每刻",phase==OPEN?IndustryScreen.num(a[32]):"—",321,131,WHITE);
        line("锚定核心  /  已投 · 需求 · 缺",phase==OPEN?a[25]+" / "+a[26]+" / "+max(0,a[26]-a[25]):"—",321,159,SOFT);
        String danger;
        if(a[18]!=0)danger="旧失稳记录 · 已终止";
        else if(a[31]==0 || unknown>0)danger="暂停 · 等待复核";
        else if(a[27]>0)danger="正在缝合";
        else if(phase!=OPEN)danger=power>0?"供能就绪":"无约束 · 失稳风险";
        else if(power==0 && a[30]<RiftControl.GRACE)danger="失电宽限  "+(RiftControl.GRACE-a[30])+" 刻";
        else if(power==0)danger="侵蚀爆炸  "+(RiftControl.FULL-a[13])+" 刻";
        else if(a[13]>=960)danger="低稳定度 · 危险";
        else if(a[28]>power*RiftControl.CAPACITY)danger="潮峰 · 余量不足";
        else danger="约束生效";
        line("安全状态",danger,321,187,phase==OPEN?accent:power>0?GREEN:GOLD);
        g.translate(222,124);
        for(int i=0;i<32;i++){
            color(i<nodes?accent:0x475060);g.fillRect(-4,-59,8,9);
            color(i%4==0?GOLD:0x555f72);g.fillRect(-1,-66,2,4);
            if(i%4==0){
                color(i<nodes?accent:GOLD);g.drawArc(-10,-66,20,10,15,150);g.drawArc(-10,-55,20,10,195,150);
            }
            g.rotate(PI/16);
        }
        for(int i=0;i<6;i++){
            int dx=(int)(1.6*RiftControl.x(i,a[20])),dz=(int)(1.6*RiftControl.z(i,a[20]));
            color(COLORS[(a[11]>>>(3*i))&7]);g.fillRect(dx-4,dz-4,8,8);
            color(i==port?WHITE:0x697084);g.drawRect(dx-5,dz-5,10,10);
        }
        g.setStroke(new BasicStroke(2));color(0x383f50);g.drawOval(-43,-43,86,86);color(accent);
        g.draw(new Arc2D.Double(-43,-43,86,86,90,-360*progress,Arc2D.OPEN));
        if(phase==OPEN){
            g.rotate(a[21]*PI/50);color(GOLD);g.fillRect(-2,-49,4,9);g.rotate(-a[21]*PI/50);
        }
        center(a[27]>0?"空间缝合":phase==SHOT?PulseTiming.stage(a[12]):NAMES[phase],0,-9,11,WHITE);center(String.format(java.util.Locale.ROOT,"%.1f%%",100*progress),0,9,14,accent);
        center(phase==OPEN?"裂隙稳定度":phase==SHOT?"震爆释放":(phase==SURVEY?"探测 ":"同步 ")+nodes+" / 32",0,24,8,SOFT);g.translate(-222,-124);
        String note=a[7]>0?WARN[a[7]]:"";if(a[17]>0&&a[7]==1)note="缺块  "+a[PulseMenu.N+1]+" / "+a[PulseMenu.N+2]+" / "+a[PulseMenu.N+3];
        if(phase==OPEN && a[18]==0 && a[27]==0 && a[31]!=0 && power==0)
            note="预计侵蚀半径 "+a[33]+" 格 · 命中致死";
        if(port>=0)note=(a[8]+RiftControl.x(port,a[20]))+" / "+a[9]+" / "+(a[10]+RiftControl.z(port,a[20]))+"  "+SOCKET[(a[11]>>>(3*port))&7];
        if(!note.isEmpty()){box(141,192,162,16,0x301e28);center(note,222,204,9,RED);}
        String[] keys={"结构检测","空间探测",phase==CHARGE?"暂停蓄能":"开始蓄能","执行震爆",a[1]==0?"启动主机":"关闭主机"};
        int[] ops={7,1,phase==CHARGE?3:2,4,8};
        if(phase==OPEN || menu.pod!=null){
            if(phase==OPEN && a[27]==0 && a[18]==0){
                button(12,"目标 −5%",12,220,82,VIOLET);button(13,"目标 +5%",96,220,82,VIOLET);
            }
            button(8,a[1]==0?"启动":"停机",348,220,82,WHITE);
        }else for(int i=0;i<5;i++)button(ops[i],keys[i],12+i*84,220,82,i==3?RED:i==4?SOFT:WHITE);
        if(phase==OPEN || menu.pod!=null)button(7,"结构检测",180,220,82,WHITE);
        if(a[19]==1)button(10,"清除测试裂隙",264,220,82,RED);
        if(a[14]!=0){
            g.setColor(new Color(3,5,9,202));g.fillRect(3,3,W-6,H-6);box(101,72,242,118,0x38323b);box(103,74,238,114,0x171924);
            box(103,74,238,2,RED);center(a[14]==2?"清除本机测试裂隙":power==0?"当前裂隙约束不足":"确认释放蓄能",222,99,13,RED);
            center(a[14]==2?"仅清除本人在此处开启的测试裂隙":"失稳将清空半径 192～384 格球内方块",222,119,10,WHITE);
            center(a[14]==2?"清空状态，不返还 EU":"命中致死。拆除震爆器无法阻止爆炸。",222,136,10,WHITE);
            button(9,"取消",126,151,85,SOFT);button(a[14]==2?11:5,a[14]==2?"确认清除":"确认震爆",222,151,96,RED);
        }
    }
}

