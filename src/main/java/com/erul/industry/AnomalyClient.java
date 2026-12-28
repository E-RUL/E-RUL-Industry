package com.erul.industry;

import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;
import static com.erul.industry.PulseRenderer.*;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.*;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;

/** Presentation only. No entity creation, chunk polling or writes to the user's volume settings. */
public final class AnomalyClient {
    private static final ResourceLocation SKY=new ResourceLocation("erulindustry","textures/effects/umbra.png");
    private static final AtomicReference<YaziSignal> scan=new AtomicReference<>(), local=new AtomicReference<>();
    private static final SoundCategory[] DUCK={SoundCategory.WEATHER,SoundCategory.BLOCKS,SoundCategory.AMBIENT};
    private static final ResourceLocation FLAKE=new ResourceLocation("erulindustry","textures/effects/violet_snow.png");
    private static final List<Flake> flakes=new ArrayList<>();
    private static final Random random=new Random();
    private static final List<Watcher> watchers=new ArrayList<>();
    private static final List<Voice> voices=new ArrayList<>();
    private static long amount;
    private static int time,stale,echo,alarm,nextVoice;
    private static float strength;
    private static volatile float volume=1;
    private static boolean held,impact;

    static void accept(YaziSignal packet) { (packet.values.length==1 ? local : scan).set(packet); }
    static void reset() {
        quiet();
        scan.set(null); local.set(null); watchers.clear(); flakes.clear();
        amount=0; strength=0; stale=0; alarm=0; held=false; impact=false;
    }
    static void quiet() {
        for (Voice v:voices) v.stop();
        voices.clear();
        echo=0; nextVoice=0;
        mix(1);
    }
    public static float gain(ISound sound,SoundCategory category) {
        if (volume>=1 || sound instanceof Voice) return 1;
        return category==SoundCategory.BLOCKS || category==SoundCategory.WEATHER || category==SoundCategory.AMBIENT ? volume : 1;
    }
    private static void mix(float gain) {
        if (abs(volume-gain)<.005 && gain!=1 || volume==gain) return;
        volume=gain;
        Minecraft mc=Minecraft.func_71410_x();
        for (SoundCategory category:DUCK) {
            float configured=mc.field_71474_y.func_151438_a(category);
            if (configured>0) mc.func_147118_V().func_147684_a(category,configured);
        }
    }
    private static final class Voice extends MovingSound {
        final double side,distance;
        int life;
        Voice(String key,double side,double distance,float level,float pitch,int life) {
            super(new ResourceLocation("erulindustry","pulse."+key));
            this.side=side; this.distance=distance; this.life=life;
            field_147662_b=level; field_147663_c=pitch;
            func_73660_a();
        }
        @Override public void func_73660_a() {
            EntityPlayer p=Minecraft.func_71410_x().field_71439_g;
            if (p==null || --life<=0) { field_147668_j=true; return; }
            double angle=toRadians(p.field_70177_z)+side;
            field_147660_d=(float)(p.field_70165_t-distance*sin(angle));
            field_147661_e=(float)(p.field_70163_u+.3);
            field_147658_f=(float)(p.field_70161_v+distance*cos(angle));
            if (life<10) field_147662_b*=.78f;
        }
        void stop() { field_147668_j=true; Minecraft.func_71410_x().func_147118_V().func_147683_b(this); }
    }
    static void sound(String key,double distance,float level,float pitch,int life) {
        Minecraft mc=Minecraft.func_71410_x();
        if (mc.field_71462_r!=null || voices.size()>=4 || mc.field_71474_y.func_151438_a(SoundCategory.BLOCKS)<=0
                || mc.field_71474_y.func_151438_a(SoundCategory.MASTER)<=0) return;
        Voice voice=new Voice(key,(random.nextBoolean()?1:-1)*(.9+random.nextDouble()),distance,level,pitch,life);
        voices.add(voice);
        mc.func_147118_V().func_147682_a(voice);
    }
    static void tick(Minecraft mc) {
        EntityPlayer p=mc.field_71439_g;
        if (p==null || mc.field_71441_e==null) { if (strength!=0 || impact || !voices.isEmpty() || !flakes.isEmpty()) reset(); return; }
        ++time;
        YaziSignal packet=local.getAndSet(null), map=scan.getAndSet(null);
        if (packet!=null && packet.dim==p.field_71093_bK) { amount=packet.values[0]; stale=0; }
        if (++stale>40) amount=0;
        int level=Dosimeter.level(amount);
        strength+=.085f*(level-strength);
        if (strength<.01) strength=0;
        held=p.func_70694_bm()!=null && p.func_70694_bm().func_77973_b()==Industry.Part.DOSIMETER.item();
        if (map!=null && held && map.dim==p.field_71093_bK && mc.field_71462_r==null) mc.func_147108_a(new Heatmap(map));
        if (mc.field_71462_r!=null || p.func_110143_aJ()<=0) { quiet(); watchers.clear(); flakes.clear(); impact=false; return; }
        if (impact && !ErosionOverlay.active()) quiet();
        boolean start=!impact && ErosionOverlay.active();
        impact=ErosionOverlay.active();
        voices.removeIf(v->v.life<=0 || !mc.func_147118_V().func_147692_c(v));
        if (start) nextVoice=0;
        if ((impact || level>=3) && --nextVoice<=0) {
            boolean near=impact || level>=5 || random.nextBoolean();
            sound("void",near?.85:6+random.nextInt(5),impact?.96f:near?.60f:.44f,.76f+random.nextFloat()*.33f,65);
            nextVoice=impact?41+random.nextInt(16):270-34*level+random.nextInt(72);
            echo=45;
        }
        if (echo>0) echo--;
        float target=impact?.14f:echo>0?.44f:1f;
        float blended=volume+(target-volume)*(target<volume?.38f:.14f);
        mix(abs(target-blended)<.025f?target:blended);
        if (held && level>0 && --alarm<=0) {
            sound("mapped",.5,.27f,.8f+level*.12f,8);
            alarm=94-level*14;
        }
        if (!held || level==0) alarm=0;
        for (Iterator<Watcher> it=watchers.iterator();it.hasNext();) if (it.next().gone(p)) it.remove();
        if (!impact && level>=4 && time%30==0 && watchers.size()<level-2) Watcher.spawn(p);
        for (Iterator<Flake> it=flakes.iterator();it.hasNext();) if (it.next().gone(p)) it.remove();
        if (!impact && level>0 && flakes.size()<16+level*5) flakes.add(new Flake(p));
    }

    @SubscribeEvent public void readout(RenderGameOverlayEvent.Text event) {
        if (!held || amount<=0 || Minecraft.func_71410_x().field_71462_r!=null) return;
        int level=Dosimeter.level(amount);
        String value=level==6 && time%63<6?"§k0000000§r":Long.toString(amount);
        event.right.add("§dΨ  "+value+" §7"+Dosimeter.LEVEL[level]);
    }
    @SubscribeEvent public void fog(EntityViewRenderEvent.RenderFogEvent event) {
        float hit=ErosionOverlay.fog();
        if (strength<=3 || Minecraft.func_71410_x().field_71462_r!=null) { if (hit<=0) return; }
        float far=event.farPlaneDistance;
        float end=strength<4 ? far+(min(72,far)-far)*max(0,strength-3) :
            strength<5 ? 72-24*(strength-4) : 48-18*(strength-5);
        float range=min(far,end);
        if (hit>0) range=min(range,2.7f+(1-hit)*(1-hit)*event.farPlaneDistance);
        glFogi(GL_FOG_MODE,GL_LINEAR); glFogf(GL_FOG_START,hit>0?.3f:range*max(.08f,.32f-.08f*(strength-3))); glFogf(GL_FOG_END,range);
    }
    @SubscribeEvent public void color(EntityViewRenderEvent.FogColors event) {
        float t=max(ErosionOverlay.fog(),min(.68f,max(0,(strength-2)*.18f)));
        if (t==0) return;
        event.red+=(.15f-event.red)*t; event.green+=(.07f-event.green)*t; event.blue+=(.23f-event.blue)*t;
    }
    public static void sky(float partial) {
        if (strength<=5 || Minecraft.func_71410_x().field_71462_r!=null) return;
        glPushAttrib(GL_ALL_ATTRIB_BITS); glPushMatrix();
        try {
            glDisable(GL_FOG); glDisable(GL_LIGHTING); glDisable(GL_CULL_FACE); glDisable(GL_ALPHA_TEST);
            glDepthMask(false); glEnable(GL_TEXTURE_2D); glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            glRotated(28+(time+partial)*.005,0,1,0); glRotated(37,1,0,0);
            Minecraft.func_71410_x().func_110434_K().func_110577_a(SKY);
            glColor4f(1,1,1,min(1,strength-5));
            glBegin(GL_QUADS);
            glTexCoord2d(0,0);glVertex3d(-28,28,-40);glTexCoord2d(1,0);glVertex3d(28,28,-40);
            glTexCoord2d(1,1);glVertex3d(28,-28,-40);glTexCoord2d(0,1);glVertex3d(-28,-28,-40);
            glEnd();
        } finally { glPopMatrix(); glPopAttrib(); }
    }

    private static final class Watcher {
        final double x,y,z,yaw;
        int age;
        Watcher(double x,double y,double z,double yaw) {
            this.x=x; this.y=y; this.z=z; this.yaw=yaw;
        }
        static void spawn(EntityPlayer p) {
            int limit=min(80,Minecraft.func_71410_x().field_71474_y.field_151451_c*16-9);
            if (limit<45) return;
            double angle=toRadians(p.field_70177_z)+(random.nextDouble()-.5)*1.9;
            double radius=45+random.nextDouble()*(limit-45);
            double x=p.field_70165_t-radius*sin(angle), z=p.field_70161_v+radius*cos(angle);
            int u=(int)floor(x),v=(int)floor(z);
            if (!p.field_70170_p.func_72899_e(u,64,v)) return;
            int top=p.field_70170_p.func_72976_f(u,v);
            if (top-p.field_70163_u>28) return;
            // A cleared impact basin can have no surface anywhere in view.
            double height=top<1 || p.field_70163_u-top>28 ? p.field_70121_D.field_72338_b : top;
            double yaw=toDegrees(atan2(p.field_70165_t-x,p.field_70161_v-z));
            watchers.add(new Watcher(x,height,z,yaw+random.nextDouble()*28-14));
        }
        boolean gone(EntityPlayer p) {
            double dx=x-p.field_70165_t,dz=z-p.field_70161_v,d=hypot(dx,dz),a=toRadians(p.field_70177_z);
            return ++age>200 || d<38 || d>89 || dz*cos(a)-dx*sin(a)<.08*d || strength<3.02;
        }
        // Faces are wound outwards. Draw only the visible sides even when fading.
        private static final int[][] FACES={
            {4,5,7,6},{1,0,2,3},{0,4,6,2},{5,1,3,7},{2,6,7,3},{0,1,5,4}
        };
        private static void block(double x,double y,double w,double h,double d,double alpha) {
            glBegin(GL_QUADS);
            for (int i=0;i<6;i++) {
                tint(i==4?0x100e1a:i<2?0x05040b:0x0a0811,alpha);
                for(int v:FACES[i]) glVertex3d(x+((v&1)==0?0:w),y+((v&2)==0?0:h),(v&4)==0?-d/2:d/2);
            }
            glEnd();
        }
        void draw() {
            double dx=RenderManager.field_78725_b-x,dz=RenderManager.field_78723_d-z, distance=hypot(dx,dz);
            double fade=min(1,min((distance-38)/10,(89-distance)/14));
            double alpha=fade*min(1,min(age,200-age)/19.)*min(1,strength-3)*.53;
            if (alpha<=0) return;
            glPushMatrix();
            glTranslated(x,y,z); glRotated(yaw,0,1,0);
            glScaled(.068,.068,.068);
            block(-4,12,8,12,4,alpha);
            block(-8.2,12,4,12,4,alpha); block(4.2,12,4,12,4,alpha);
            block(-4.1,0,4,12,4,alpha); block(.1,0,4,12,4,alpha);
            glTranslated(0,24,0);
            glRotated(toDegrees(atan2(dx,dz))-yaw,0,1,0);
            glRotated(-toDegrees(atan2(RenderManager.field_78726_c-y-1.9,distance)),1,0,0);
            block(-4,0,8,8,8,alpha);
            glPopMatrix();
        }
    }

    private static final class Flake {
        final double x,y,z,speed,radius,phase;
        final int life;
        int age;
        Flake(EntityPlayer p) {
            x=p.field_70165_t+random.nextDouble()*26-13;
            z=p.field_70161_v+random.nextDouble()*26-13;
            y=p.field_70163_u+random.nextDouble()*8+1;
            speed=.024+random.nextDouble()*.036;
            radius=.028+random.nextDouble()*.041;
            phase=random.nextDouble()*2*PI;
            life=145+random.nextInt(145);
        }
        boolean gone(EntityPlayer p) {
            return ++age>=life || abs(p.field_70165_t-x)>20 || abs(p.field_70161_v-z)>20 || strength==0;
        }
        void draw(float partial,EntityPlayer p) {
            double t=age+partial, dx=x+.72*sin(phase+t*.024), dz=z+.52*cos(phase+t*.017),dy=y-speed*t;
            double distance=sqrt(p.func_70092_e(dx,dy,dz));
            double alpha=min(1,min(t,life-t)/19)*min(1,min(distance-1,(18-distance)/5))*min(1,strength);
            if (alpha<=0) return;
            glPushMatrix(); glTranslated(dx,dy,dz);
            glRotatef(-p.field_70177_z,0,1,0); glRotatef(p.field_70125_A,1,0,0);
            glColor4d(1,1,1,.92*alpha);
            glBegin(GL_QUADS);
            glTexCoord2f(0,0); glVertex3d(-radius,radius,0);
            glTexCoord2f(1,0); glVertex3d(radius,radius,0);
            glTexCoord2f(1,1); glVertex3d(radius,-radius,0);
            glTexCoord2f(0,1); glVertex3d(-radius,-radius,0);
            glEnd(); glPopMatrix();
        }
    }

    @SubscribeEvent public void ambient(RenderWorldLastEvent e) {
        Minecraft mc=Minecraft.func_71410_x();
        if (strength==0 || impact || mc.field_71462_r!=null || mc.field_71439_g==null) return;
        glPushAttrib(GL_ALL_ATTRIB_BITS); glPushMatrix();
        try {
            glEnable(GL_DEPTH_TEST); glDepthMask(false); glDisable(GL_ALPHA_TEST); glDisable(GL_LIGHTING);
            glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            glTranslated(-RenderManager.field_78725_b,-RenderManager.field_78726_c,-RenderManager.field_78723_d);
            // Use a separate extinction curve for distant silhouettes, retaining terrain depth.
            glDisable(GL_FOG); glDisable(GL_TEXTURE_2D); glEnable(GL_CULL_FACE); glCullFace(GL_BACK);
            for (Watcher w:watchers) w.draw();
            glDisable(GL_CULL_FACE); glEnable(GL_TEXTURE_2D);
            mc.func_110434_K().func_110577_a(FLAKE);
            for (Flake f:flakes) f.draw(e.partialTicks,mc.field_71439_g);
        } finally { glPopMatrix(); glPopAttrib(); }
    }
}
