package com.erul.industry;

import java.awt.*;
import java.awt.geom.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

/** Shared client panel. Native item slots are never transformed with the artwork. */
abstract class IndustryScreen extends GuiContainer {
    static final int W=316;
    static final String[] STAGE={"萌芽期","生长期","成熟期","完全体"};
    static final String[] POSITION={"1 号","2 号","3 号","4 号"};
    static final String[] INFO={"等待检查","等待母本","等待模块接入","稳定剂不足","成长阶段不足","供电不足",
        "等待投料","输出空间不足","生产中","异常增殖","检查主体结构","检查模块仓室","需要 UEV 能源仓","抑制信号偏离","失控冷却","已关机"};
    static String status(int i){return i<0?"空机位":i<INFO.length?INFO[i]:"待机";}
    static String num(long n){return String.format(Locale.US,"%,d",n);}
    static String pct(double n){return String.format(Locale.ROOT,"%.2f%%",n);}
    static final Font FONT=font();
    private static Font font(){
        File f=new File(Minecraft.func_71410_x().field_71412_D,"fonts/NotoSansSC-VF.ttf");
        if(f.isFile())try{return Font.createFont(Font.TRUETYPE_FONT,f);}catch(Exception ignored){}
        return new Font(Font.SANS_SERIF,Font.PLAIN,12);
    }
    private static final PanelTexture MAIN=new PanelTexture(),ART=new PanelTexture(),CREST=new PanelTexture();
    private final ArrayList<Runnable> clicks=new ArrayList<>(),icons=new ArrayList<>();
    private final ArrayList<Rectangle> regions=new ArrayList<>();
    private final Container menu;
    final int start;
    int H,I,B,D,page,mx,my,mode,stage,heroKind=-1;
    Color paper,face,ink,soft,gold,edge,red,tint;
    Graphics2D g;
    private int revision,hot=-1,last=-1;
    private long change,frame;
    private String tip;
    private ItemStack hover;
    IndustryScreen(Container m,int first){super(m);menu=m;start=first;field_146999_f=W;}
    boolean compact(){return false;}
    @Override public void func_73866_w_(){
        field_147000_g=H=Math.min(compact()?211:302,Math.max(compact()?182:232,field_146295_m-52));
        super.func_73866_w_();
        I=H-102;B=compact()?I-7:Math.min(I-63,70+(H-232)*2/3);D=I-7-B;
        for(int i=0;i<36;i++){
            net.minecraft.inventory.Slot s=menu.func_75139_a(start+i);
            s.field_75223_e=14+i%9*18;s.field_75221_f=I+i/9*18+(i>=27?4:0);
        }
        layout();revision++;
    }
    void slot(int index,int x,int y){
        menu.func_75139_a(index).field_75223_e=x;menu.func_75139_a(index).field_75221_f=y;
    }
    void layout(){}
    void go(int p){if(page!=p)change=System.currentTimeMillis();page=p;layout();revision++;}
    void send(int id){field_146297_k.field_71442_b.func_78756_a(menu.field_75152_c,id);revision++;}
    boolean over(int x,int y,int w,int h){return mx>=x && mx<x+w && my>=y && my<y+h;}
    void action(int x,int y,int w,int h,Runnable r){regions.add(new Rectangle(x,y,w,h));clicks.add(r);}
    int hit(){for(int i=0;i<regions.size();i++)if(regions.get(i).contains(mx,my))return i;return -1;}
    @Override protected void func_73864_a(int x,int y,int mouse){
        mx=x-field_147003_i;my=y-field_147009_r;
        int i=hit();
        if(i>=0 && mouse==0 && field_146297_k.field_71439_g.field_71071_by.func_70445_o()==null){
            clicks.get(i).run();regions.clear();revision++;return;
        }
        super.func_73864_a(x,y,mouse);
    }
    static Color mix(Color a,Color b,float f){
        return new Color(a.getRed()+Math.round((b.getRed()-a.getRed())*f),a.getGreen()+Math.round((b.getGreen()-a.getGreen())*f),
            a.getBlue()+Math.round((b.getBlue()-a.getBlue())*f));
    }
    private long transition;
    private double from,to;
    private double shade(long now){return from+(to-from)*Math.min(1,(now-transition)/900d);}
    Color tone(int light,int dark,int ritual){return mode==2?new Color(ritual):mix(new Color(light),new Color(dark),(float)shade(frame));}
    void palette(){
        paper=tone(0xfbfaf6,0x170e15,0x161416);face=tone(0xf6f4ec,0x28121b,0x251e1a);
        ink=tone(0x172431,0xffebcf,0xffefd4);soft=tone(0x596371,0xd3a8a5,0xcab797);
        gold=tone(0x895909,0xffb479,0xe5b969);edge=tone(0xdbcba8,0x73313b,0x715032);
        red=tone(0xab2036,0xff6b73,0xff806d);tint=tone(0xb48b40,0xd63246,0xc5974b);
    }
    void fill(Color c,int x,int y,int w,int h){g.setColor(c);g.fillRect(x,y,w,h);}
    void card(int x,int y,int w,int h,Color c,Color line){
        fill(c,x,y,w,h);g.setColor(line);g.setStroke(new BasicStroke(.52f));g.drawRect(x,y,w,h);
        if(w>=110 && h>=18 && y>=B && mode!=2)
            Sigil.ground(g,x,y,w,h,mode,tint,(frame%120000)*Math.PI/6000);
    }
    void label(String s,int x,int y,int w,double size,Color color,int align){
        if(s==null||s.isEmpty())return;
        Font f=FONT.deriveFont(Font.BOLD,(float)size);
        double width=f.getStringBounds(s,g.getFontRenderContext()).getWidth();
        if(width>w)f=f.deriveFont((float)(size*w/width));
        FontMetrics fm=g.getFontMetrics(f);
        g.setColor(color);g.setFont(f);
        float px=(float)(x+align*(w-f.getStringBounds(s,g.getFontRenderContext()).getWidth())*.5);
        float py=(float)(y+(fm.getAscent()-fm.getDescent())*.5);
        g.drawString(s,px,py);
        if(size>9)g.drawString(s,px+.23f,py);
    }
    void text(String s,int x,int y,int w,Color c){label(s,x,y,w,8.6,c,0);}
    void pair(String a,String b,int x,int y,int w,Color c){
        text(a,x,y,w*45/100,soft);label(b,x+w*45/100,y,w-w*45/100,8.7,c,2);
    }
    void btn(int x,int y,int w,int h,String title,Runnable r){button(x,y,w,h,title,r,false);}
    void button(int x,int y,int w,int h,String title,Runnable r,boolean selected){
        boolean on=r!=null&&over(x,y,w,h);
        Color bg=selected?ink:on?mix(face,tint,.22f):face;
        card(x,y,w,h,bg,on||selected?tint:edge);
        label(title,x+2,y+h/2,w-4,8.5,selected?paper:r==null?soft:on?gold:ink,1);
        if(r!=null)action(x,y,w,h,r);
    }
    void footer(boolean enabled,int enable,int disable,String extra,Runnable r){
        button(11,H-22,92,16,enabled?"■   停止运行":"▷   启动运行",()->send(enabled?disable:enable),true);
        btn(110,H-22,94,16,extra,r);
        btn(211,H-22,94,16,page==2?"返回总览":"◇   生产诊断",()->go(page==2?0:2));
    }
    void header(String code,String title,boolean formed,boolean checked,int check){
        Sigil.brand(g,22,15,mode,ink,tint);
        label("E-RUL  /  "+code,40,8,154,6.2,gold,0);
        label(title,40,20,155,11.5,ink,0);

        label(formed?"已成型":"未成型",202,16,38,8,formed?gold:red,1);
        btn(245,7,60,17,checked?"已检测":"◇  检测结构",()->send(check));
        fill(edge,11,29,294,1);fill(tint,11,29,29,1);
    }
    void hero(String title,String subtitle,double progress,int kind,int growth){
        heroKind=kind;stage=growth;
        card(11,34,294,B-38,face,edge);
        int gap=(B-65)/3;
        label(title,18,41+gap,178,10.8,ink,0);
        text(subtitle,18,B-13-gap,178,gold);
        for(int i=0;i<35;i++)fill(i<35*progress?tint:mix(face,edge,.6f),18+5*i,B-8,4,2);
    }
    void tooltip(String s,int x,int y,int w,int h){if(over(x,y,w,h))tip=s;}
    void icon(ItemStack s,int x,int y){
        if(s==null)return;
        icons.add(()->{
            RenderHelper.func_74520_c();
            field_146296_j.func_82406_b(field_146289_q,field_146297_k.func_110434_K(),s,x,y);
            RenderHelper.func_74518_a();GL11.glDisable(GL11.GL_DEPTH_TEST);
            if(over(x,y,16,16))hover=s;
        });
    }
    @Override public void func_73863_a(int x,int y,float dt){
        hover=null;
        super.func_73863_a(x,y,dt);
        if(hover!=null)func_146285_a(hover,x,y);
        else if(tip!=null)func_146283_a(java.util.Arrays.asList(tip.split("\n")),x,y);
    }
    abstract int theme();
    abstract void content();
    private void paint(Graphics2D gg){
        g=gg;prepare(g);palette();tip=null;heroKind=-1;icons.clear();regions.clear();clicks.clear();
        int[] x={0,8,W-16,W-12,W-1,W-1,W-9,14,10,0};
        int[] y={8,0,0,4,4,H-9,H-1,H-1,H-5,H-5};
        g.setColor(paper);g.fillPolygon(x,y,x.length);g.setStroke(new BasicStroke(1));g.setColor(tint);g.drawPolygon(x,y,x.length);
        if(mode!=2){
            double t=(frame%120000)*Math.PI/6000;
            Sigil.ground(g,181,I-2,125,78,mode,tint,t);
            if(D>0)Sigil.ground(g,11,B,294,D,mode,tint,-t);
        }
        fill(edge,11,I-5,294,1);fill(tint,11,I-5,20,1);
        for(int i=0;i<36;i++)card(13+i%9*18,I-1+i/9*18+(i>=27?4:0),18,18,mix(face,edge,.18f),edge);
        content();
        fill(tint,132,H-3,52,1);fill(red,157,H-4,2,2);
    }
    static void prepare(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
    private static IndustryScreen owner;
    @Override protected void func_146976_a(float partial,int x,int y){
        mx=x-field_147003_i;my=y-field_147009_r;
        long now=System.currentTimeMillis();
        mode=theme();
        if(owner!=this){owner=this;to=from=mode==1?1:0;last=-1;}
        if((mode==1?1:0)!=to){from=shade(now);to=mode==1?1:0;transition=now;}
        int scale=Math.max(2,Math.min(4,new ScaledResolution(field_146297_k,field_146297_k.field_71443_c,field_146297_k.field_71440_d).func_78325_e()));
        int h=hit();
        if(h!=hot||revision!=last||now-frame>=(now-transition<900?50:125)){
            hot=h;last=revision;frame=now;
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_CURRENT_BIT|GL11.GL_COLOR_BUFFER_BIT);
        GL11.glPushMatrix();
        try{
            GL11.glTranslated(field_147003_i,field_147009_r,0);
            GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_DEPTH_TEST);
            MAIN.draw(frame+"/"+System.identityHashCode(this)+"/"+revision,0,0,W,H,scale,this::paint);
            final long tick=now/33;
            final double phase=(tick%36000000)*Math.PI/600;
            CREST.draw(tick+"/"+mode,163,3,38,24,scale,a->{
                prepare(a);Sigil.crest(a,mode,tint,phase);
            });
            if(heroKind>=0){
                ART.draw(tick+"/"+mode+"/"+heroKind+"/"+stage,199,35,105,B-40,scale,a->{
                    prepare(a);Sigil.paint(a,105,B-40,heroKind,mode,stage,phase,face);
                });
            }
            for(Runnable i:icons)i.run();
            if(now-change<170){
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                func_73734_a(10,32,306,I-6,((int)((170-now+change)*.85)<<24)|(paper.getRGB()&0xffffff));
            }
        }finally{GL11.glPopMatrix();GL11.glPopAttrib();GL11.glColor4f(1,1,1,1);}
    }
    @Override public void func_146281_b(){if(owner==this)owner=null;super.func_146281_b();}
}
