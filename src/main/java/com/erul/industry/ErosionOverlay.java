package com.erul.industry;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGameOver;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;

/** Client only. The same seed restores the entire sequence after a reconnect. */
final class ErosionOverlay {
    private static final String[] TEXT={
        "我为何而在？","我是谁？","我在何处？","何以为我？","我可曾在？","我自何来？",
        "谁在梦我？","我可曾醒？","此刻何年？","昨日未至。","来世已尽。","我尚未生。",
        "谁唤我名？","谁借我眼？","此声非我。","谁在听？","他们无面。","身后是我。",
        "此身何属？","一身几人？","哪一个我？","谁替我活？","我见我死。","我已无名。"
    };
    private static final int[] START={4,38,61,79,94,106,116,125,133,140,146};
    private static final int WIDTH=192,HEIGHT=42;
    private static final PanelTexture atlas=new PanelTexture();
    private static final AtomicReference<PulseSignal.Impact> next=new AtomicReference<>();
    private static ErosionOverlay playing;
    private final long seed;
    private final Cue[] cues=new Cue[START.length];
    private int age,since;

    private static final class Cue {
        final int line,start,end;
        final double x,y,size;
        Cue(int line,int index,int band,Random random){
            this.line=line;
            start=START[index];
            int nextInBand=index+3<START.length?START[index+3]:ErosionImpact.END;
            end=min(nextInBand,start+38+random.nextInt(9));
            x=.04+.92*random.nextDouble();
            y=(band+.27+.46*random.nextDouble())/3;
            size=.74+.42*random.nextDouble();
        }
    }
    private ErosionOverlay(long seed){
        this.seed=seed;
        Random random=new Random(seed);
        int[] pool=new int[TEXT.length];
        for(int i=0;i<pool.length;i++)pool[i]=i;
        int band=random.nextInt(3),step=1+random.nextInt(2);
        for(int i=0;i<cues.length;i++){
            int pick=random.nextInt(pool.length-i);
            cues[i]=new Cue(pool[pick],i,(band+i*step)%3,random);
            pool[pick]=pool[pool.length-1-i];
        }
    }
    static void accept(PulseSignal.Impact packet){next.set(packet);}
    static void reset(){playing=null;next.set(null);}
    static void update(Minecraft mc){
        PulseSignal.Impact packet=next.getAndSet(null);
        if(packet!=null && packet.age<0 && ErosionDeath.dead(mc.field_71439_g)){
            ErosionDeath.phase(mc.field_71439_g,ErosionDeath.NORMAL);
        }
        if(packet!=null && packet.age==ErosionImpact.END && mc.field_71439_g!=null){
            // Only the server's confirmed death can end this life. Vanilla selects
            // GuiGameOver when closing the current GUI on a zero-health player.
            playing=null;
            ErosionDeath.phase(mc.field_71439_g,ErosionDeath.DEAD);
            if(!(mc.field_71462_r instanceof GuiGameOver))mc.func_147108_a(null);
            return;
        }
        if(mc.field_71439_g==null || mc.field_71439_g.func_110143_aJ()<=0 || packet!=null && packet.age<0){
            playing=null;
            return;
        }
        if(packet!=null){
            if(playing==null || packet.seed!=playing.seed)playing=new ErosionOverlay(packet.seed);
            playing.age=packet.age;
            playing.since=0;
        }
        if(playing==null)return;
        if(packet==null && playing.since<ErosionImpact.SYNC)playing.since++;
        // A small downward drift avoids vanilla's hovering kick. Never grant flight.
        mc.field_71439_g.field_70143_R=0;
        mc.field_71439_g.field_70181_x=max(-.06,mc.field_71439_g.field_70181_x);
    }
    // Keep the final frame covered until the server confirms death, even across a late sync.
    private double time(float partial){
        return min(ErosionImpact.END-1,age+min(ErosionImpact.SYNC,since+partial));
    }
    static boolean active() { return playing!=null; }
    static float fog() { return playing==null?0:(float)unit((playing.time(0)-8)/22); }
    static void camera(float partial,double shake){
        if(playing==null || shake<=0)return;
        double t=playing.time(partial);

        double phase=(playing.seed&255)*.025;
        double impulse=shake*(12*exp(-.13*t)+1.3*exp(-.05*t))*unit(1-t/45);
        for (Cue cue:playing.cues) {
            double dt=t-cue.start;
            if (dt>=0 && dt<4) impulse+=shake*.86*exp(-.66*dt);
        }
        glRotated(impulse*(.72*cos(t*1.92)+.38*sin(t*2.73+phase)),1,0,0);
        glRotated(impulse*.76*sin(t*2.28+phase),0,1,0);
        glRotated(impulse*.49*cos(t*1.36-phase),0,0,1);
    }
    private static void lettering(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(IndustryScreen.FONT.deriveFont(Font.BOLD,27f));
        for(int i=0;i<TEXT.length;i++){
            int x=(WIDTH-g.getFontMetrics().stringWidth(TEXT[i]))/2,y=i*HEIGHT+31;
            g.setColor(new Color(0x9c060006,true));
            g.drawString(TEXT[i],x+1,y+2);
            g.setColor(new Color(0xd61622));
            g.drawString(TEXT[i],x,y);
        }
    }
    private static double unit(double n){return max(0,min(1,n));}
    private void draw(double t,int width,int height,boolean reduced){
        double dark=(reduced?.64:1)*unit((t+1)/5);
        glDisable(GL_TEXTURE_2D);
        glShadeModel(GL_SMOOTH);
        glBegin(GL_TRIANGLE_FAN);
        glColor4d(.022,.006,.026,.56*dark);
        glVertex2d(width*.5,height*.45);
        glColor4d(.012,0,.008,.94*dark);
        glVertex2d(0,0);glVertex2d(width,0);glVertex2d(width,height);glVertex2d(0,height);glVertex2d(0,0);
        glEnd();
        atlas.update("erosion",WIDTH,HEIGHT*TEXT.length,2,ErosionOverlay::lettering);
        atlas.bind();
        double scale=min(width/940.,height/590.);
        for(Cue cue:cues){
            if(t<=cue.start || t>=cue.end)continue;
            double alpha=unit((t-cue.start)/5)*unit((cue.end-t)/8);
            double w=WIDTH*scale*cue.size,h=HEIGHT*scale*cue.size;
            double x=(width-w)*cue.x,y=(height*.79-h)*cue.y;
            double v=cue.line/(double)TEXT.length,b=(cue.line+1.)/TEXT.length;
            double drift=exp(-.33*(t-cue.start));
            if (drift>.025) {
                double offset=scale*drift*19;
                glColor4d(.78,.08,.15,alpha*.55);
                glBegin(GL_QUADS);
                glTexCoord2d(0,v);glVertex2d(x+offset,y-2);
                glTexCoord2d(1,v);glVertex2d(x+w+offset,y-2);
                glTexCoord2d(1,b);glVertex2d(x+w+offset,y+h-2);
                glTexCoord2d(0,b);glVertex2d(x+offset,y+h-2);
                glEnd();
            }
            glColor4d(1,1,1,alpha);
            glBegin(GL_QUADS);
            glTexCoord2d(0,v);glVertex2d(x,y);
            glTexCoord2d(1,v);glVertex2d(x+w,y);
            glTexCoord2d(1,b);glVertex2d(x+w,y+h);
            glTexCoord2d(0,b);glVertex2d(x,y+h);
            glEnd();
        }
    }
    // Render after GUIs as well as the HUD, including a hidden HUD. Never draw on the death screen.
    static void render(TickEvent.RenderTickEvent event,boolean reduced){
        if(playing==null || event.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.func_71410_x();
        double t=playing.time(event.renderTickTime);
        if(mc.field_71462_r instanceof GuiGameOver)return;
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glMatrixMode(GL_PROJECTION);glPushMatrix();glLoadIdentity();
        glOrtho(0,mc.field_71443_c,mc.field_71440_d,0,-1,1);
        glMatrixMode(GL_MODELVIEW);glPushMatrix();glLoadIdentity();
        try{
            glDisable(GL_LIGHTING);glDisable(GL_DEPTH_TEST);glDisable(GL_ALPHA_TEST);
            glDisable(GL_CULL_FACE);glDepthMask(false);glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            playing.draw(t,mc.field_71443_c,mc.field_71440_d,reduced);
        }finally{
            glPopMatrix();glMatrixMode(GL_PROJECTION);glPopMatrix();glPopAttrib();
        }
    }
}
