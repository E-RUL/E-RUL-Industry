package com.erul.industry;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.culling.Frustrum;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import java.util.*;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;
import static com.erul.industry.PulseLayout.*;

/** One camera-relative pass for the entire instrument, including independently loaded rifts. */
public final class PulseRenderer {
    private static final List<View> views=new ArrayList<>();
    private static final double TAU=PI*2;
    private static final int COLD=0x99ccff, WHITE=0xe9eeff, LILAC=0xb295ff, HOT=0xff748c;
    private static final double[] noise=new double[1024];
    static {Random r=new Random(31896);for(int i=0;i<noise.length;i++)noise[i]=r.nextDouble()-.5;}
    private static final java.util.concurrent.ConcurrentLinkedQueue<PulseSignal> pending=new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static double shake;
    private static boolean reduced;
    private static int tick;
    static void register(){
        net.minecraftforge.common.config.Configuration cfg=new net.minecraftforge.common.config.Configuration(
            new java.io.File(Minecraft.func_71410_x().field_71412_D,"config/erul-pulse.cfg"));
        cfg.load();
        shake=cfg.getFloat("shake","client",1,0,1,"Camera impulse strength. 0 disables shake.");
        reduced=cfg.getBoolean("reducedFlash","client",false,"Lower intensity of the blast.");
        if(cfg.hasChanged())cfg.save();
        PulseRenderer renderer=new PulseRenderer();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new AnomalyClient());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(renderer);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(renderer);
    }
    @SubscribeEvent(priority=cpw.mods.fml.common.eventhandler.EventPriority.LOWEST)
    public void overlay(cpw.mods.fml.common.gameevent.TickEvent.RenderTickEvent event){
        ErosionOverlay.render(event,reduced);
    }
    private static final class View {
        PulseSignal s;World world;int last;double distance;
        final PulseAudio audio=new PulseAudio();
        boolean witness,retiring;
        int reaction,mask;
        double loss;
        void accept(PulseSignal incoming){
            if(s==null || s.phase!=PulseTile.SHOT)loss=incoming.progress;
            else if(s.paid!=incoming.paid)reaction=20;
            mask=RiftClamps.visibleMask(mask,incoming.mask,incoming.closing,
                s!=null && s.rotation==incoming.rotation && incoming.id.equals(s.id));
            last=tick;
            s=incoming;
        }
        double offset(float partial){
            return s.advancing?min(s.phase==6?.99:3.99,tick-last+partial):0;
        }
    }
    static void accept(PulseSignal s){pending.add(s);}
    private static void remove(View v){v.audio.stop();views.remove(v);}
    @SubscribeEvent public void unload(net.minecraftforge.event.world.WorldEvent.Unload e){
        if(e.world.field_72995_K){
            pending.clear();
            ErosionOverlay.reset();
            AnomalyClient.reset();
            PlantRenderer.reset();
            for(int i=views.size()-1;i>=0;i--)if(views.get(i).world==e.world)remove(views.get(i));
        }
    }
    @SubscribeEvent public void update(cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent e){
        if(e.phase!=cpw.mods.fml.common.gameevent.TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.func_71410_x();World w=mc.field_71441_e;
        if(mc.func_147113_T()) { AnomalyClient.quiet(); return; }
        ErosionOverlay.update(mc);
        tick++;
        AnomalyClient.tick(mc);
        PlantRenderer.tick(mc,tick);
        for(PulseSignal s;(s=pending.poll())!=null;){
            if(w==null||w.field_73011_w.field_76574_g!=s.dim)continue;
            View match=null;
            for(View v:views)if(!v.retiring && v.world==w && v.s.x==s.x && v.s.z==s.z && v.s.y==s.y){match=v;break;}
            if(s.phase<0){
                if (s.phase==-2) PlantRenderer.blast(s,tick);
                if(match!=null && match.s.id.equals(s.id))match.retiring=true;
                continue;
            }
            if(match!=null&&!match.s.id.equals(s.id)){remove(match);match=null;}
            if(match==null){match=new View();views.add(match);}
            if(match.s!=null&&match.s.phase==6&&s.phase==6&&s.age<match.s.age)continue;
            if(s.phase==6&&s.age<PulseTiming.HIT)match.witness=true;
            match.world=w;match.accept(s);
        }
        for(int i=views.size()-1;i>=0;i--){
            View v=views.get(i);PulseSignal s=v.s;
            if(w!=v.world||mc.field_71439_g==null||tick-v.last>44){remove(v);continue;}
            if(v.retiring){
                v.audio.fade();
                if(v.audio.quiet())remove(v);
                continue;
            }
            if(v.reaction>0)v.reaction--;
            v.loss+=(s.progress-v.loss)*.24;
            v.distance=sqrt(mc.field_71439_g.func_70092_e(s.x+.5,s.y+.5,s.z+.5));
            if(tick-v.last>(s.age>=PulseTiming.END?27:6))v.audio.fade();
            else v.audio.update(s,v.distance);
        }
    }
    public static void camera(float partial){
        ErosionOverlay.camera(partial,shake);
        if(shake<=0||views.isEmpty())return;
        double pitch=0,yaw=0,roll=0;
        for(View v:views){
            if(v.world!=Minecraft.func_71410_x().field_71441_e||!v.witness||v.s.phase!=6||!v.s.advancing||v.distance>=192)continue;
            double t=v.s.age+v.offset(partial)-PulseTiming.HIT;
            if(t< -26||t>=64||t<0&&t>=-10)continue;
            double fall=unit((192-v.distance)/160);
            double amp=shake*fall*(t<0?.26*unit((26+t)/16):4.1*exp(-max(0,t-5)*.157)+.97*exp(-t*.043)*unit((64-t)/14));
            double k=v.s.id.hashCode()%313;
            pitch+=amp*(.61*sin(t*1.69+k)+.39*cos(t*2.6)+ (t>=0?1.05*exp(-t*.48):0));
            yaw+=amp*(.6*sin(t*2.11-k)+.32*cos(t*.85+k));
            roll+=amp*.37*cos(t*1.51+k);
        }
        if(abs(pitch)+abs(yaw)+abs(roll)<.0001)return;
        glRotated(pitch,1,0,0);glRotated(yaw,0,1,0);glRotated(roll,0,0,1);
    }
    @SubscribeEvent(priority=cpw.mods.fml.common.eventhandler.EventPriority.LOWEST)
    public void render(RenderWorldLastEvent e){
        World w=Minecraft.func_71410_x().field_71441_e;
        if (w==null) return;
        PlantRenderer.render(tick+e.partialTicks,reduced);
        Frustrum frustum=null;
        for(View v:views){
                if(w!=v.world || v.retiring || v.distance>704)continue;
                PulseSignal s=v.s;
                if (s.phase==PulseTile.SHOT && s.age>=PulseTiming.END) {
                    if (frustum==null) {
                        frustum=new Frustrum();
                        frustum.func_78547_a(RenderManager.field_78725_b,RenderManager.field_78726_c,RenderManager.field_78723_d);
                    }
                    int r=s.collapse>0 ? 80 : 62;
                    if (!frustum.func_78548_b(s.x-r,s.y-r,s.z-r,s.x+1+r,s.y+1+r,s.z+1+r)) continue;
                }
                glPushAttrib(GL_ALL_ATTRIB_BITS);glPushMatrix();
                try{
                    glTranslated(s.x+.5-RenderManager.field_78725_b,s.y+.5-RenderManager.field_78726_c,s.z+.5-RenderManager.field_78723_d);
                    glDisable(GL_TEXTURE_2D);glDisable(GL_LIGHTING);glDisable(GL_ALPHA_TEST);
                    glDisable(GL_CULL_FACE);glEnable(GL_DEPTH_TEST);glEnable(GL_BLEND);glDepthMask(false);
                    glBlendFunc(GL_SRC_ALPHA,GL_ONE);
                    draw(v,(w.func_82737_E()%72000)+e.partialTicks,
                        s.collapse>0?min(20,tick-v.last+e.partialTicks):v.offset(e.partialTicks),e.partialTicks);
                }finally{glPopMatrix();glPopAttrib();}
            }

    }

    static void tint(int c,double a){glColor4d((c>>16)/255.,((c>>8)&255)/255.,(c&255)/255.,max(0,min(1,a)));}
    private static double unit(double t){return min(1,max(0,t));}
    static void arc(double r,double y,double a,double length,double width,int c,double alpha){
        int n=2+(int)(abs(length)*max(12,r));
        glBegin(GL_QUAD_STRIP);
        for(int i=0;i<=n;i++){
            double f=(double)i/n,t=a+length*f,x=sin(t),z=-cos(t);
            tint(c,alpha*min(1,f*4));glVertex3d(x*(r-width),y,z*(r-width));glVertex3d(x*(r+width),y,z*(r+width));
        }
        glEnd();
    }
    static void ray(double x,double y,double z,double u,double v,double w,double size,int c,double a){
        double horizontal = hypot(u-x,w-z);
        double dx = horizontal == 0 ? size : (w-z)*size/horizontal;
        double dz = horizontal == 0 ? 0 : (x-u)*size/horizontal;
        double length = hypot(horizontal,v-y);
        if (length == 0) return;
        double nx = (v-y)*dz/length, ny = horizontal*size/length, nz = -(v-y)*dx/length;
        glBegin(GL_QUADS);tint(c,a);
        glVertex3d(x-dx,y,z-dz);glVertex3d(u-dx,v,w-dz);glVertex3d(u+dx,v,w+dz);glVertex3d(x+dx,y,z+dz);
        glVertex3d(x-nx,y-ny,z-nz);glVertex3d(u-nx,v-ny,w-nz);
        glVertex3d(u+nx,v+ny,w+nz);glVertex3d(x+nx,y+ny,z+nz);
        glEnd();
    }
    static void bead(double x,double y,double z,double r,int c,double a){
        tint(c,a);
        for(int j=-1;j<=1;j+=2){
            glBegin(GL_TRIANGLE_FAN);glVertex3d(x,y+r*j,z);glVertex3d(x+r,y,z);glVertex3d(x,y,z+r);
            glVertex3d(x-r,y,z);glVertex3d(x,y,z-r);glVertex3d(x+r,y,z);glEnd();
        }
    }
    // Fixed directions and connected cells. Growth is sampled, never regenerated per frame.
    private static final int RAYS=144, ROWS=6, SPOKES=17;
    private static final double[][] jets=new double[RAYS][3],grid=new double[(ROWS+1)*SPOKES][3];
    static {
        for(int i=0;i<RAYS;i++){
            double h=2.*(i+.5)/RAYS-1,r=sqrt(1-h*h);
            jets[i]=new double[]{cos(i*2.39996)*r,h,sin(i*2.39996)*r};
        }
    }
    static void globe(double r,int c,double alpha,int n){
        for(int i=0;i<n;i++){
            double a=PI*i/n,b=PI*(i+1)/n;
            glBegin(GL_QUAD_STRIP);
            for(int k=0;k<=2*n;k++){
                double x=cos(k*PI/n),z=sin(k*PI/n);
                tint(c,alpha*(.65+.35*sin(k+i)));
                glVertex3d(x*r*sin(a),r*cos(a),z*r*sin(a));
                glVertex3d(x*r*sin(b),r*cos(b),z*r*sin(b));
            }
            glEnd();
        }
    }
    private static void belt(double r,double t,double f,double alpha){
        if(r<.15)return;
        for(int j=0;j<3;j++){
            double y=(j-1)*(.45+f*.74)*unit(r/4);
            glBegin(GL_QUAD_STRIP);
            for(int i=0;i<=192;i++){
                double a=TAU*i/192,x=sin(a),z=-cos(a),k=.55+.45*cos(a*8-t*.15+j);
                double b=r+(j-1)*.32+sin(4*a+t*.1)*.24;
                tint(j==1?WHITE:LILAC,alpha*(.08+.39*k));
                glVertex3d(x*b,y-.56,z*b);glVertex3d(x*b,y+.56,z*b);
            }
            glEnd();
            for(int i=0;i<8;i++)arc(r+.18*j,y,t*.034*(j==1?-1:1)+i*PI/4,.67,.12+j*.08,j==0?LILAC:COLD,alpha*.84);
        }
    }
    private static void draw(View v,double t,double delta,float partial){
        PulseSignal s=v.s;
        double distance=v.distance,loss=v.loss/RiftLedger.LIMIT;
        boolean reaction=v.reaction>0;
        boolean scan=s.phase==1,shot=s.phase==6;
        double age=shot?min(PulseTiming.END,s.age+delta):0;
        double f=shot?1:scan?s.age/(double)PulseTile.SCAN:s.progress/10000.;
        double compress=shot?unit(age/PulseTiming.QUIET):0;
        double power=shot?unit((PulseTiming.QUIET-age)/6):1;
        double boom=age-PulseTiming.HIT;
        double flash=reduced?.23:1, response=shot&&boom>=0?flash*unit(1-boom/16):0;
        if(power+response>0){
            double r=BAND*(1-compress*compress),focus=(FOCUS)*compress;
            for(int i=0;i<NODES;i++){
                double a=i*TAU/NODES;
                double level=scan?unit(1-((i+64-(int)(f*64))%32)/8.):unit(f*NODES-i);
                double intensity=level*power+response;
                if(intensity<=0)continue;
                double x=nx[i],z=nz[i];
                bead(x,0,z,.94,COLD,intensity);
                if(scan||shot||i%4==0||i%4==2)
                    ray(x,0,z,scan?0:r*sin(a),scan?5+sin(t*.08)*4:focus,scan?0:-r*cos(a),shot?.072:.052,scan?COLD:LILAC,intensity*(shot?.84:.57));
            }
            if(scan){arc(34*(1-(t%40)/40),2,0,TAU,.22,COLD,.59);return;}
            for(int i=0;i<DOCKS;i++)for(int sign=-1;sign<=1;sign+=2){
                double turn=TAU*i/DOCKS,charge=unit((f-.03*i)*1.55);
                for(int h=1;h<=DECK;h++){
                    double active=unit(charge*DECK-h+1)*power+response;
                    if(active<=0)continue;
                    double x=sin(turn)*.91,z=-cos(turn)*.91;
                    ray(bx[i][h-1]-x,(h-1)*sign,bz[i][h-1]-z,bx[i][h]-x,h*sign,bz[i][h]-z,
                        .18,h<7?HOT:LILAC,active*(.58+.36*cos(h*.67-t*.26)));
                }
                double glow=unit((charge-.87)*8)*power+response;
                if(glow<=0)continue;
                double x=bx[i][DECK],z=bz[i][DECK],y=sign*DECK;
                bead(x,y,z,1.14,WHITE,glow);
                double a=shot?1:pow(unit(cos(t*.095+turn*3+sign)),3);
                ray(x,y,z,r*sin(turn),focus,-r*cos(turn),shot?.15:.09,COLD,a*glow);
                ray(x,y,z,r*sin(turn),focus,-r*cos(turn),.49,LILAC,a*glow*.18);
            }
            if(power>0){
                glPushMatrix();glTranslated(0,focus,0);belt(r,t,f,unit(f*2)*power);glPopMatrix();
            }
        }
        if(!shot)return;
        glPushMatrix();glTranslated(0,FOCUS,0);
        if(boom<0){
            double strength=unit(age/18),r=(.25+4.2*sin(compress*PI)*strength);
            globe(r,WHITE,.61*strength,14);globe(r*1.37,LILAC,.19*strength,13);
            for(int i=0;i<6;i++){
                glPushMatrix();glRotated(t*2+i*60,0,1,0);glRotated(i*29+26,1,0,0);
                arc(r*1.54+.17*i,0,t*.1,4,.11,COLD,power);glPopMatrix();
            }
            for(int i=0;i<RAYS;i++){
                double k=1-(t*.028+i*.618)%1;
                bead(jets[i][0]*k*23,jets[i][1]*k*17,jets[i][2]*k*23,.12,WHITE,power*(1-k));
            }
        }else if(boom<58){
            double q=unit((boom+.3)/(PulseTiming.FRACTURE-PulseTiming.HIT)),fall=(1-q)*(1-q);
            double radius=98*pow(q,.78);
            if(q<1){
                globe(23*sin(pow(q,.57)*PI),COLD,.54*fall*flash,18);
                globe(radius,LILAC,.21*(1-q)*flash,distance<140?24:13);
                for(int j=0;j<7;j++){
                    glPushMatrix();glRotated(j*26,0,0,1);glRotated(j*39,1,0,0);
                    arc(radius,0,0,TAU,.42,COLD,.68*(1-q)*flash);glPopMatrix();
                }
                for(int j=0;j<9;j++)arc(1.13*radius-j*.76,0,0,TAU,.8, j<2?WHITE:LILAC,(1-q)*(9-j)*.085*flash);
            }
            for(int i=0;i<RAYS;i++){
                double[] d=jets[i];double r=(.6+noise[i]*.86)*radius;
                if(q<1)ray(d[0]*r*.41,d[1]*r*.41,d[2]*r*.41,d[0]*r,d[1]*r,d[2]*r,.09+i%5*.023,i%3==0?WHITE:COLD,flash*(1-q));
                double h=(1-exp(-boom*.09))*(13+noise[i]*22);
                if(i%3==0)bead(d[0]*h,d[1]*h,d[2]*h,.23+abs(noise[i]),LILAC,unit((58-boom)/25)*flash);
            }
        }
        glPopMatrix();
        if(age>PulseTiming.FRACTURE){
            double close=s.closing==0?0:s.closing+delta;
            double seal=unit(close/80);
            double extent=unit((age-150)/130.)*(1-seal);
            double open=.032+.12*unit((age-140)/60)+.64*unit((age-200)/120)+.208*unit((age-320)/8);
            if(s.collapse>0 && s.advancing) {
                double inward=unit(1-(s.collapse-delta)/60.0);
                if (inward>0) {
                    open*=1-inward*inward;
                    extent*=1-inward*inward*inward;
                    for(int i=0;i<48;i++) {
                        double radius=(1-((i*.618+inward*2)%1))*72;
                        double[] p=jets[i*3];
                        ray(p[0]*radius,p[1]*radius,p[2]*radius,p[0]*(radius+3),p[1]*(radius+3),p[2]*(radius+3),.1,LILAC,inward*.8);
                    }
                    bead(0,0,0,3*inward,WHITE,inward*.65);
                }
            }
            if(age<PulseTiming.END)fracture(age,t,extent,open,loss);
            if(close>0){
                open*=1-seal;
                fracture(360-260*seal,t,extent,open,loss);
                sealWave(close);
            }
            if(extent<=0)return;
            int particles=Minecraft.func_71410_x().field_71474_y.field_74362_aa;
            int motes=particles>=2 || distance>320 ? 0 : distance>160 || particles==1 || reduced ? 60 : 310;
            rift(t,extent,open,loss,s.flow>0,close>0 || reaction,motes);
            constraints(v,t,extent,open,loss,partial,particles);
        }
    }
    private static void edge(double[] a,double[] b,double f,double alpha){
        if(f<=0)return;
        double x=a[0]+(b[0]-a[0])*f,y=a[1]+(b[1]-a[1])*f,z=a[2]+(b[2]-a[2])*f;
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
        ray(a[0],a[1],a[2],x,y,z,.26,0x120a26,alpha);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE);
        ray(a[0],a[1],a[2],x,y,z,.075,LILAC,alpha*.84);
    }
    // Three folded sheets meet on the same torn spine. A fixed seed keeps neighbouring
    // triangles connected until their individual release cues, even after reloading.
    private static void fracture(double age,double t,double extent,double open,double loss){
        double scale=RiftControl.breadth(loss),height=RiftControl.height(loss);
        glPushMatrix();glRotated(RiftControl.angle(t),0,1,0);
        for(int sheet=0;sheet<3;sheet++){
            int seed=sheet*127;
            double tilt=sheet==0?0:sheet==1?1.14:-1.07;
            double radius=sheet==0?23.1:sheet==1?21.4:20.5;
            for(int j=0;j<=ROWS;j++)for(int i=0;i<SPOKES;i++){
                int n=j*SPOKES+i,k=seed+n;
                double angle=(i+noise[k]*.93)*TAU/SPOKES+sheet*.096;
                double r=j==0?0:radius*(j+noise[k+381]*(j==ROWS?.64:1.12))/ROWS;
                double u=r*cos(angle),y=r*sin(angle);
                double fold=r*(noise[k+519]*.57+.21*sin(angle*3+sheet));
                double h=48+96*y/height;
                int layer=(int)max(0,min(96,round(h)));
                // Trace the fissure as the two halves separate. The outer perimeter barely moves.
                double width=abs(h-48)<48*extent?RiftControl.width(layer,t,open)*scale:0;
                double shift=copySign(width*max(0,1-abs(u)/17),u);
                double[] p=grid[n];
                p[0]=u*cos(tilt)-fold*sin(tilt)+RiftControl.axis(layer,t)*scale+shift;
                p[1]=y;
                p[2]=u*sin(tilt)+fold*cos(tilt);
            }
            for(int j=0;j<ROWS;j++)for(int i=0;i<SPOKES;i++){
                int n=j*SPOKES+i,m=(j+1)*SPOKES+(i+1)%SPOKES,k=n+seed;
                double[] a=grid[n],b=grid[n+SPOKES],c=grid[m];
                double birth=PulseTiming.FRACTURE+sheet*5+j*13+12*(.5+noise[k]);
                double growth=unit((age-birth)/11);
                if(growth<=0)continue;
                double detach=k%3==0?PulseTiming.BREAK:min(PulseTiming.BREAK,
                    max(birth+18,200+(ROWS-j)*9+77*(.5+noise[k+383])));
                double flight=unit((age-detach)/(22+14*(noise[k+104]+.5)));
                double fade=(1-flight)*unit((PulseTiming.END-age)/11);
                if(fade<=0)continue;
                double stress=0;
                for(int cue=2;cue<PulseTiming.CUES.length;cue++){
                    double delta=age-PulseTiming.CUES[cue];
                    if(delta>=0 && delta<9 && (k%4==cue%4||cue==PulseTiming.CUES.length-1))stress=1-delta/9;
                }
                if(flight>0){
                    glPushMatrix();
                    boolean inward=k%5<2;
                    double drift=inward?-flight:flight*(.8+noise[k+604]);
                    glTranslated(a[0]*(1+drift),a[1]+flight*(inward?-a[1]*.47:noise[k]*19),a[2]*(1+drift));
                    glRotated(flight*(112+noise[k]*160),1,noise[k+77],.34);
                    if(inward)glScaled(1-flight,1-flight,1-flight);
                    glTranslated(-a[0],-a[1],-a[2]);
                }
                edge(a,b,growth,fade*(.67+stress));
                if(j==ROWS-1 || k%3!=1)edge(b,c,unit(2*growth-1),fade*.76);
                if(growth>.55){
                    if(j!=0 && k%3!=2)edge(c,a,unit((growth-.55)*2.23),fade*.54);
                    glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
                    glBegin(GL_TRIANGLES);
                    tint(0x100925,fade*growth*.56);glVertex3d(a[0],a[1],a[2]);
                    tint(k%4==0?COLD:LILAC,fade*(.18+stress*.56));glVertex3d(b[0],b[1],b[2]);
                    tint(WHITE,fade*(.12+.33*flight+noise[k]*.2));glVertex3d(c[0],c[1],c[2]);
                    glEnd();glBlendFunc(GL_SRC_ALPHA,GL_ONE);
                }
                if(flight>0)glPopMatrix();
            }
        }
        glPopMatrix();
    }
    // All clamps use one retained buffer. There is no tile access or particle spawning here.
    private static final RiftClamps clamps = new RiftClamps();
    private static final java.nio.FloatBuffer axes = org.lwjgl.BufferUtils.createFloatBuffer(16);
    private static final java.nio.FloatBuffer projection = org.lwjgl.BufferUtils.createFloatBuffer(16);

    private static void constraints(View v,double t,double extent,double open,double loss,float partial,int particles) {
        PulseSignal s=v.s;
        if (v.mask==0 || extent<=0 || open<=0) return;
        Minecraft mc=Minecraft.func_71410_x();
        glGetFloatv(GL_MODELVIEW_MATRIX,axes);
        glGetFloatv(GL_PROJECTION_MATRIX,projection);
        double pixel=2*v.distance/max(1.,abs(projection.get(5))*mc.field_71440_d);
        double day=unit(.48+.78*cos(v.world.func_72826_c(partial)*TAU));
        clamps.sample(v.mask,s.rotation,s.flow,t,loss,extent,open,v.distance,pixel,particles,reduced,
            s.closing>0,axes.get(2),axes.get(6),axes.get(10));
        // Opaque terrain and the already drawn fracture remain in the depth buffer. Rear and
        // forward arms each have their own ink pass, so the foreground edge survives overlaps.
        ribbons(0,clamps.split,day);
        ribbons(clamps.split,clamps.count,day);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE);
    }

    private static void ribbons(int from,int end,double day) {
        if (from>=end) return;
        boolean far=clamps.detail==0;
        for(int layer=far||reduced?1:0;layer<4;layer++) {
            glBlendFunc(GL_SRC_ALPHA,layer==1 || layer==2 ? GL_ONE_MINUS_SRC_ALPHA : GL_ONE);
            glBegin(GL_QUADS);
            double size=layer==0?2.24:layer==1?1:layer==2?.61:.21;
            double alpha=layer==0?.135:layer==1?.97:layer==2?.975:(reduced?.22:.34+.31*day);
            for(int k=from;k<end;k++) {
                RiftClamps.Path p=clamps.paths[k];
                int color=layer==0?0x466aff:layer==1?0x191447:layer==3?0xbbecff:
                    !p.fore?0x8274fc:p.kind==RiftClamps.GRIP?0x9997ff:0x52dafa;
                tint(color,alpha*p.power);
                if(p.n==1) {
                    double r=p.radius*(layer==3?.41:size);
                    double x=p.x[0],y=p.y[0],z=p.z[0];
                    double a=axes.get(0)*r,b=axes.get(4)*r,c=axes.get(8)*r;
                    double u=axes.get(1)*r*1.35,v=axes.get(5)*r*1.35,w=axes.get(9)*r*1.35;
                    glVertex3d(x+a,y+b,z+c);glVertex3d(x+u,y+v,z+w);
                    glVertex3d(x-a,y-b,z-c);glVertex3d(x-u,y-v,z-w);
                } else for(int i=1;i<p.n;i++) {
                    knot(p,i-1,size);knot(p,i,size);knot(p,i,-size);knot(p,i-1,-size);
                }
            }
            glEnd();
        }
    }

    private static void knot(RiftClamps.Path p,int i,double w) {
        glVertex3d(p.x[i]+w*p.dx[i],p.y[i]+w*p.dy[i],p.z[i]+w*p.dz[i]);
    }
    private static void sealWave(double close){
        double wave=unit((close-78)/22);
        if(wave<=0 || wave>=1)return;
        for(int i=0;i<3;i++){
            glPushMatrix();glRotated(7*i-7,1,0,1);
            arc(1+wave*(21+i*4),0,0,TAU,.12+.28*(1-wave),i==1?WHITE:COLD,1-wave);
            glPopMatrix();
        }
        globe(2.8*(1-wave),LILAC,(1-wave)*.6,10);
    }
    private static void rift(double t,double extent,double open,double loss,boolean restrained,boolean reacting,int motes){
        int layers=48+(int)(48*extent),rim=reacting?0xffdb97:loss>.69?HOT:restrained?COLD:LILAC;
        glPushMatrix();glTranslated(0,FOCUS,0);glRotated(RiftControl.angle(t),0,1,0);
        glScaled(RiftControl.breadth(loss),RiftControl.height(loss)/72,RiftControl.breadth(loss));
        glTranslated(0,-36,0);
        glDepthMask(true);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
        for(int j=0;j<16;j++){
            glBegin(GL_QUAD_STRIP);
            for(int i=96-layers;i<=layers;i++){
                double x=RiftControl.axis(i,t),r=RiftControl.width(i,t,open);
                for(int k=j;k<=j+1;k++){
                    double a=k*TAU/16+i*.011,v=sin(a*3+i*.16-t*.04);
                    tint(v>.66?0x27183e:v>.04?0x160e2b:0x09071b,1);
                    glVertex3d(x+r*cos(a),i*.75,r*.55*sin(a));
                }
            }
            glEnd();
        }
        glDepthMask(false);glBlendFunc(GL_SRC_ALPHA,GL_ONE);
        for(int j=0;j<12;j++){
            glBegin(GL_QUAD_STRIP);
            for(int i=96-layers;i<=layers;i++){
                double a=j*TAU/12+i*.011,r=RiftControl.width(i,t,open),x=RiftControl.axis(i,t);
                double glow=min(1,open*3)*(.44+.27*sin(i*.16-t*.09+j))*(1+loss*.24)*(reacting?1.52:1);
                tint(j%3==0?WHITE:rim,glow);glVertex3d(x+cos(a)*r*1.05,i*.75,sin(a)*r*.59);
                tint(rim,0);glVertex3d(x+cos(a)*(r*1.15+1.3),i*.75,sin(a)*(r*.7+1.3));
            }
            glEnd();
        }
        for(int j=0;j<19;j++){
            int base=6+j*4;
            if(layers<=base || base<96-layers)continue;
            double a=j*2.4+t*.005;
            glBegin(GL_LINE_STRIP);
            for(int i=0;i<10;i++){
                double r=RiftControl.width(base,t,open)+i*(.65+loss*.85);
                tint(rim,min(1,open*3)*(1-i*.1));glVertex3d(RiftControl.axis(base,t)+cos(a)*r,base*.75+i*.57+noise[j*10+i]*2.5,sin(a)*r*.68);
            }
            glEnd();
        }
        for(int j=0;j<motes;j++){
            double a=j*2.39996+t*.011,h=(j*.618+t*.0018)%1;
            int i=(int)(96*h);if(i>layers || i<96-layers)continue;
            double k=(j*.31+t*(.005+.006*loss))%1;
            double r=RiftControl.width(i,t,open)+k*k*(6+loss*10);
            double x=RiftControl.axis(i,t)+r*cos(a),z=r*.6*sin(a);
            bead(x,i*.75,z,j%14==0?.33:.042+.077*k,j%3==0?WHITE:rim,(1-k)*open);
        }
        glPopMatrix();
    }
}
