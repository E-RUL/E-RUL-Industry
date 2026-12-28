package com.erul.industry;

import static com.erul.industry.PulseRenderer.*;
import static java.lang.Math.*;
import static com.erul.industry.ReactorMotion.ramp;
import static org.lwjgl.opengl.GL11.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;

/** Render from server heartbeats. Interpolate reactor motion between confirmed server samples. */
final class PlantRenderer {
    private static final ConcurrentLinkedQueue<PlantSignal> pending=new ConcurrentLinkedQueue<>();
    private static final List<View> machines=new ArrayList<>();
    private static final List<Wave> waves=new ArrayList<>();
    private static final net.minecraft.util.ResourceLocation STAR =
        new net.minecraft.util.ResourceLocation("erulindustry", "textures/effects/void_star.png");
    private static final net.minecraft.util.ResourceLocation SEAL =
        new net.minecraft.util.ResourceLocation("erulindustry", "textures/effects/constraint.png");
    private static final net.minecraft.util.ResourceLocation WAVE =
        new net.minecraft.util.ResourceLocation("erulindustry", "textures/effects/wavefront.png");
    private static int stellarMesh;
    private static final int LILAC=0xc090ff, ICE=0x98eeff;
    private static final double TAU=2*PI;
    private static final class View {
        PlantSignal state;
        int last;
        double previousAge, phaseBase;
        double age(double tick) {
            double q = max(0, min(1, (tick-last)/4));
            return previousAge + (state.age-previousAge)*q;
        }
    }
    private static final class Wave {
        final PulseSignal event;
        final int start;
        Wave(PulseSignal s,int tick) { event=s; start=tick; }
    }
    static void accept(PlantSignal s) { pending.add(s); }
    static void reset() { pending.clear(); machines.clear(); waves.clear(); }
    static void blast(PulseSignal s,int tick) {
        if (waves.size()==4) waves.remove(0);
        waves.add(new Wave(s,tick));
        AnomalyClient.sound("impact",1,1,.65f,55);
        AnomalyClient.sound("shatter",3,.75f,.76f,51);
    }
    static void tick(Minecraft mc,int tick) {
        waves.removeIf(w->tick-w.start>240);
        machines.removeIf(v->tick-v.last>26);
        for (PlantSignal msg;(msg=pending.poll())!=null;) {
            if (mc.field_71441_e==null || msg.dim!=mc.field_71441_e.field_73011_w.field_76574_g) continue;
            View view=null;
            for (View v:machines) {
                PlantSignal s=v.state;
                if (msg.kind==s.kind && msg.x==s.x && msg.y==s.y && msg.z==s.z) { view=v; break; }
            }
            if (view==null) {
                if (machines.size()>=32) continue;
                view=new View(); machines.add(view);
            }
            if (view.state == null) {
                view.previousAge = msg.age;
            } else if (msg.age < view.state.age) {
                // Keep the surface orientation at the seam, including a final and first packet in one tick.
                view.phaseBase += view.age(tick);
                view.previousAge = 0;
            } else {
                view.previousAge = view.age(tick);
            }
            view.state=msg; view.last=tick;
        }
    }
    private static void origin(int x,int y,int z) {
        glTranslated(x+.5-RenderManager.field_78725_b,y+.5-RenderManager.field_78726_c,z+.5-RenderManager.field_78723_d);
    }
    static void render(double t,boolean reduced) {
        if (machines.isEmpty() && waves.isEmpty()) return;
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        try {
            glDisable(GL_LIGHTING); glDisable(GL_TEXTURE_2D); glDisable(GL_ALPHA_TEST); glDisable(GL_CULL_FACE);
            glEnable(GL_DEPTH_TEST); glDepthMask(false); glEnable(GL_BLEND);
            for (View v:machines) {
                PlantSignal s=v.state;
                glPushMatrix();
                try {
                    origin(s.x,s.y,s.z);
                    glRotated(toDegrees(atan2(-s.dz,s.dx)),0,1,0); glScaled(1,1,s.basis);
                    glBlendFunc(GL_SRC_ALPHA,GL_ONE);
                    double gain=min(1,(26+v.last-t)/14);
                    switch (s.kind) {
                        case 0: dish(t,gain); break;
                        case 1: reactor(t,gain,v); break;
                        case 2: siphon(t,gain,s.groups); break;
                        case 3: collider(t,gain); break;
                        case 4: magnet(t, gain, v.age(t), s.groups * .01, s.branch); break;
                    }
                } finally { glPopMatrix(); }
            }
            for (Wave wave:waves) {
                PulseSignal s=wave.event;
                glPushMatrix();
                try { origin(s.x,s.y,s.z); aftermath(s.progress,t-wave.start,reduced); }
                finally { glPopMatrix(); }
            }
        } finally { glPopAttrib(); }
    }
    private static void dish(double t,double gain) {
        for (int i=0;i<42;i++) {
            double q=(t*.013+i*.618)%1, a=i*2.39, r=6+i%17;
            double x=r*cos(a), y=r*sin(a), z=PlantLayout.bowl((int)(r*r))-1;
            if (q<.5) z-=88*(1-q*2);
            else if (q<.8) {
                double k=(.8-q)/.3;
                x*=k; y*=k; z=2+(z-2)*k;
            } else {
                double k=(q-.8)*5;
                x=(i%2==0?17:-17)*k; y=((i&2)==0?16:-16)*k; z=3+21*k;
            }
            bead(x,36+y,z,.19,i%3==0?ICE:LILAC,gain*.8);
        }
        bead(0,36,-.65,.92+.22*sin(t*.13),ICE,.45*gain);
    }
    private static void vertex(int col, int row) {
        double u=col/112., v=row/56.;
        double lat=PI*(.5-v), lon=TAU*u;
        glTexCoord2d(u,v);
        glVertex3d(cos(lon)*cos(lat),sin(lat),sin(lon)*cos(lat));
    }
    private static void surface(double radius, double angle, double opacity) {
        if (stellarMesh==0) {
            stellarMesh=glGenLists(1);
            glNewList(stellarMesh,GL_COMPILE);
            for (int row=0;row<56;row++) {
                glBegin(GL_QUAD_STRIP);
                for (int col=0;col<=112;col++) {
                    vertex(col,row+1);
                    vertex(col,row);
                }
                glEnd();
            }
            glEndList();
        }
        glPushMatrix();
        glRotated(angle,0,1,0); glScaled(radius,radius,radius);
        glColor4d(1,1,1,opacity); glCallList(stellarMesh);
        glPopMatrix();
    }
    private static void star(double t, double r, double gain, int basis, double flare) {
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glPushMatrix();
        try {
            glEnable(GL_CULL_FACE); glCullFace(GL_BACK); glFrontFace(basis<0?GL_CW:GL_CCW);
            glEnable(GL_TEXTURE_2D);
            Minecraft.func_71410_x().func_110434_K().func_110577_a(STAR);
            glRotated(22,0,0,1);
            glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            glDepthMask(gain > .85);
            surface(r*.985,-t*.34,gain);
            glDepthMask(false);
            surface(r,t*.18,gain*.96);
            glDisable(GL_TEXTURE_2D); glDisable(GL_CULL_FACE);
            glBlendFunc(GL_SRC_ALPHA,GL_ONE);
            double scale = min(1, r / 4);
            for(int i=0;i<7;i++) {
                glRotated(51,1,.2,.4);
                double phase=t*.008+i*2.4;
                arc(r+.04,0,phase,.42+.21*sin(phase),.074,LILAC,gain*.75);
                double x=0,y=0,z=0;
                for (int j=0;j<=20;j++) {
                    double q=j/20., angle=phase+q*.35;
                    double lift=scale*sin(PI*q)*(.88+.64*sin(phase*3))*(1+1.5*flare);
                    double u=(r+lift)*cos(angle), w=(r+lift)*sin(angle), h=.29*sin(4*PI*q);
                    if(j>0) ray(x,y,z,u,h,w,.034,ICE,gain*(.42+.24*sin(t*.07+i)));
                    x=u; y=h; z=w;
                }
            }
            for(int j=0;j<12;j++) {
                double q=(t*.027+j*.38)%1, side=j%2==0?1:-1;
                double spread=scale*(.31+q*1.7);
                bead(spread*cos(j),side*(r+scale*3.3*q),spread*sin(j),.12*(1-q),ICE,gain*(1-q));
            }
        } finally { glPopMatrix(); glPopAttrib(); }
    }
    // Three concentric tracks sample disjoint radial strips of one transparent atlas.
    private static void sealPoint(double angle, double uvRadius, double radius, double height) {
        double x = cos(angle), z = sin(angle);
        glTexCoord2d(.5 + x*uvRadius/2048, .5 + z*uvRadius/2048);
        glVertex3d(x*radius, height, z*radius);
    }

    private static void track(double size, int inner, int outer, double height, double angle, double open) {
        glPushMatrix();
        glRotated(angle,0,1,0);
        for (int sector=0; sector<6; sector++) {
            double center = PI/2 + sector*PI/3;
            glPushMatrix();
            glTranslated(open*cos(center),0,open*sin(center));
            glBegin(GL_QUAD_STRIP);
            for (int k=-24; k<=24; k++) {
                double a = center + k*PI/144;
                sealPoint(a,inner,size*inner/1024,height);
                sealPoint(a,outer,size*outer/1024,height);
            }
            glEnd();
            glPopMatrix();
        }
        glPopMatrix();
    }

    private static void seal(double phase, double age, double r, double gain) {
        double unlock = ramp(age,350,365) * (1-ramp(age,378,400));
        double lock = ramp(age,280,346) * (1-ramp(age,350,366));
        double size = 8 + 13*ramp(age,40,230) - 15*lock - 13*ramp(age,350,366);
        double light = gain * (.86 + .12*lock + .07*sin(phase*.05)) * (1-.62*unlock);
        glPushMatrix();
        glRotated(27,0,0,1); glRotated(-35,1,0,0);
        glEnable(GL_TEXTURE_2D);
        Minecraft.func_71410_x().func_110434_K().func_110577_a(SEAL);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
        glColor4d(1,1,1,light);
        track(size,867,1024,0,phase*.14,4*unlock);
        glColor4d(.7,.53,1,light*.83);
        track(size,867,1024,-.34,phase*.14,4*unlock);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE);
        glColor4d(.83,.71,1,light);
        track(size,761,867,.2,phase*.7,3*unlock);
        glColor4d(.83,.69,1,light*.36);
        track(size,867,1024,.05,phase*.14,4*unlock);
        glColor4d(.96,.83,1,light);
        track(size,630,761,-.14,-phase*.34,1.8*unlock);
        glDisable(GL_TEXTURE_2D);
        if (age < 350) {
            for (int i=0; i<6; i++) {
                double a = PI*i/3 + toRadians(phase*.34);
                double x = size*.67*cos(a), z = size*.67*sin(a), y = 0;
                for (int k=1; k<=14; k++) {
                    double q = k/14., d = size*.67*(1-q)+r*q;
                    double bend = a + sin(q*PI)*(.16+.045*sin(phase*.23+i+k));
                    double u = d*cos(bend), w = d*sin(bend), h = sin(q*PI)*sin(phase*.13+i)*.74;
                    ray(x,y,z,u,h,w,.046,LILAC,light*.88);
                    x=u; y=h; z=w;
                }
            }
        }
        glPopMatrix();
    }

    private static void wings(double age, double r, double gain, boolean release) {
        double charge = ramp(age,0,36)*(1-ramp(age,342,353));
        double draw = release ? 0 : ramp(age,350,366)*(1-ramp(age,384,400));
        for (int i=0; i<3; i++) {
            glPushMatrix();
            if (i==1) glRotated(90,0,0,1);
            if (i==2) glRotated(90,1,0,0);
            for (int sign=-1; sign<=1; sign+=2) {
                for (int k=0; k<9; k++) {
                    double q = (age*.023 + k/9.)%1;
                    double a = k*2.4 + age*.062;
                    double d = (1-q)*31 + q*r;
                    double spread = 1.6*(1-q);
                    bead(spread*cos(a),sign*d,spread*sin(a),.09+.08*q,0xe1ccff,charge*gain*sin(PI*q));
                    if (draw<=0) continue;
                    double pull = ramp(age,354+k*2,381+k*2);
                    double arc = (1-pull)*min(8,r*.5);
                    double x=arc*cos(a), z=arc*sin(a), y=sign*(r*.65*(1-pull)+32*pull);
                    ray(x,y,z,x*.65,y+(sign*32-y)*.52,z*.65,.17,0xd99156,draw*.6*gain);
                    ray(x*.65,y+(sign*32-y)*.52,z*.65,0,sign*32,0,.085,0xffedab,draw*.6*gain);
                    bead(x,y,z,.45,0xffefcc,draw*gain);
                }
            }
            glPopMatrix();
        }
    }

    private static void shell(double phase, double age, double r, double light, boolean release) {
        glEnable(GL_TEXTURE_2D);
        Minecraft.func_71410_x().func_110434_K().func_110577_a(WAVE);
        glPushMatrix(); glRotated(22,0,0,1);
        // The alpha-tested ridges break up as the wave thins. Both hemispheres remain visible.
        glEnable(GL_ALPHA_TEST);
        glAlphaFunc(GL_GREATER,(float)(.025+.21*ramp(age,369,399)));
        surface(r,phase*.18,light*.53);
        surface(r*.985,-phase*.34,light*.23);
        glDisable(GL_ALPHA_TEST); glPopMatrix(); glDisable(GL_TEXTURE_2D);
        if (!release) return;
        for (int i=0; i<76; i++) {
            double a=i*2.39996, y=(i+.5)/38.-1, d=sqrt(1-y*y);
            double x=d*cos(a), z=d*sin(a), distance=r*(1+.055*sin(i*2.7));
            double tail=distance*(.84+.11*cos(i));
            ray(x*tail,y*tail,z*tail,x*distance,y*distance,z*distance,.044,LILAC,light*.6);
            bead(x*distance,y*distance,z*distance,.1+.09*sin(i),0xeee0ff,light);
        }
    }

    private static void reactor(double t,double gain,View v) {
        glTranslated(0,40,40);
        double age = v.age(t), phase = age + v.phaseBase;
        boolean release = v.state.branch == 1;
        double r = ReactorMotion.radius(age,release);
        double wave = ramp(age,350,362);
        double flare = ramp(age,220,280)*(1-ramp(age,280,338));
        double light = gain * (1-ramp(age,release ? 379 : 363,release ? 400 : 386));
        if (wave < 1) star(phase,r,gain*(1-wave),v.state.basis,flare);
        if (wave > 0) star(phase,.5,gain*wave,v.state.basis,0);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE);
        double focus = ramp(age,313,344)*(1-ramp(age,350,358));
        if (focus > 0) {
            globe(r*1.1,0xffe5ff,.52*focus*gain,16);
            for (int i=1; i<=6; i++) globe(r*(1+.25*i),LILAC,.06*focus*gain,12);
        }
        wings(age,r,gain,release);
        seal(phase,age,r,gain);
        if (wave > 0) shell(phase,age,r,light*wave,release);
    }
    private static final net.minecraft.util.ResourceLocation DUST =
        new net.minecraft.util.ResourceLocation("erulindustry", "textures/effects/stardust.png");
    private static final net.minecraft.util.ResourceLocation FLOW =
        new net.minecraft.util.ResourceLocation("erulindustry", "textures/effects/magnet_flow.png");
    private static final java.nio.FloatBuffer axes = org.lwjgl.BufferUtils.createFloatBuffer(16);

    // Read the local camera axes once, after the structure's rotation and optional reflection.
    private static void beginDust() { beginDust(DUST); }
    private static void beginDust(net.minecraft.util.ResourceLocation texture) {
        glGetFloatv(GL_MODELVIEW_MATRIX, axes);
        glEnable(GL_TEXTURE_2D);
        Minecraft.func_71410_x().func_110434_K().func_110577_a(texture);
        glBegin(GL_QUADS);
    }

    private static void quad(int cell, double x, double y, double z, double dx, double dy, double dz,
            double wx, double wy, double wz, int color, double light) {
        if (light <= .002) return;
        double u = (cell % 2) * .5, v = (cell / 2) * .5;
        tint(color, light);
        glTexCoord2d(u+.001,v+.001); glVertex3d(x-dx-wx,y-dy-wy,z-dz-wz);
        glTexCoord2d(u+.499,v+.001); glVertex3d(x+dx-wx,y+dy-wy,z+dz-wz);
        glTexCoord2d(u+.499,v+.499); glVertex3d(x+dx+wx,y+dy+wy,z+dz+wz);
        glTexCoord2d(u+.001,v+.499); glVertex3d(x-dx+wx,y-dy+wy,z-dz+wz);
    }

    private static void spark(int cell, double x, double y, double z, double r, int color, double light) {
        quad(cell,x,y,z,r*axes.get(0),r*axes.get(4),r*axes.get(8),
            r*axes.get(1),r*axes.get(5),r*axes.get(9),color,light);
    }

    private static void trail(int cell, double x, double y, double z, double a, double b, double c,
            double width, int color, double light) {
        double dx=(a-x)*.5, dy=(b-y)*.5, dz=(c-z)*.5;
        double u=axes.get(6)*dz-axes.get(10)*dy;
        double v=axes.get(10)*dx-axes.get(2)*dz;
        double w=axes.get(2)*dy-axes.get(6)*dx;
        double scale=width/max(.0001,sqrt(u*u+v*v+w*w));
        quad(cell,x+dx,y+dy,z+dz,dx,dy,dz,u*scale,v*scale,w*scale,color,light);
    }

    private static void siphon(double t,double gain,int groups) {
        beginDust();
        for (int n=0; n<groups; n++) {
            double center=5+8*n;
            for (int i=0; i<24; i++) {
                double seed=i*2.39996+n*4.15;
                double cycle=t*(.009+.002*sin(seed))+seed;
                double q=cycle-floor(cycle), side=i%2==0?1:-1;
                int lane=((i*3+n)%5-2)*6;
                double lip=14+side*(13-PlantLayout.combRise(lane));
                double pull=ramp(q,.06,.69), turn=ramp(q,.62,1);
                double curl=sin(5*q+seed)*(1-pull);
                double x=(lane+4*curl)*(1-turn);
                double y=14+side*(1.7+1.4*cos(seed))*(1-pull)+(lip-14)*pull+side*turn*(13-abs(lip-14));
                double z=center-.87-(1-pull)*(3.8+1.9*cos(seed+q*4));
                double light=gain*ramp(q,0,.14)*(1-ramp(q,.89,1))*(.76+.24*sin(t*.24+seed));
                double size=.56+.25*cos(seed*7)+.29*pull;
                double bend=ramp(q,.56,.86);
                trail(1,x+lane*.24*bend,y-side*(.65+1.8*pull)*(1-bend),z-.85*(1-pull),
                    x,y,z,size*.44,0xd5b3ff,light);
                spark(0,x,y,z,size,0xf2daff,light);
                spark(0,x,y,z,size*.37,0xffffff,light);
                if (i<10) {
                    double focus=gain*(.49+.19*sin(seed+t*.14));
                    trail(1,lane,14+side*3,center-.9,lane,lip,center-.9,.22,0xb895ff,focus);
                    trail(1,lane,lip,center-.9,0,14+side*13,center-.9,.25,0xe2cfff,focus);
                    spark(0,lane,lip,center-.9,1.25,0xe6d6ff,focus);
                }
            }
        }
        glEnd();
        glDisable(GL_TEXTURE_2D);
    }

    private static void collider(double t,double gain) {
        beginDust();
        for (int sign=-1; sign<=1; sign+=2) {
            double phase=.97+sign*t/160;
            int color=sign>0?0xc2eaff:0xe7b6ff;
            double[] head=PlantLayout.track(phase);
            double[] last=head;
            for (int i=1; i<=32; i++) {
                double q=i/32.;
                double[] p=PlantLayout.track(phase-sign*q*.0625);
                double light=gain*(1-q)*(1-q);
                for (int layer=0; layer<2; layer++) {
                    double h=layer==0?.48:3.68;
                    double intensity=light*(layer==0?1:.75);
                    trail(2,p[0],p[1]+h,p[2],last[0],last[1]+h,last[2],1.7-q,color,.85*intensity);
                    trail(2,p[0],p[1]+h,p[2],last[0],last[1]+h,last[2],.53-.31*q,0xffffff,intensity);
                    double twist=t*.22+sign*layer*PI;
                    for (int strand=-1; strand<=1; strand+=2) {
                        double angle=twist+i*.23;
                        double spread=strand*(.12+q*1.35);
                        trail(2,p[0]+spread*cos(angle),p[1]+h+spread*sin(angle),p[2],
                            last[0]+spread*cos(angle-.23),last[1]+h+spread*sin(angle-.23),last[2],
                            .19,color,intensity*.76);
                    }
                    if (i%3==0) {
                        double a=i*2.4+t*.19;
                        spark(0,p[0]+sin(a)*q,p[1]+h+cos(a)*q,p[2],.72,color,intensity);
                    }
                }
                last=p;
            }
            spark(0,head[0],head[1]+.48,head[2],3,color,gain);
            spark(0,head[0],head[1]+3.68,head[2],2.3,color,gain);
        }
        // Both bunches cross at phase .47 or .97, on alternating elevated and lowered tracks.
        double q=(t%80)/12;
        if (q<1) {
            double y=((long)(t/80)%2==0?14:26)+.48;
            double light=gain*(1-q)*(1-q);
            spark(3,0,y,56,9+6*q,0xf4e6ff,light);
            spark(0,0,y,56,5,0xffffff,light);
            for (int i=0; i<18; i++) {
                double a=i*2.39996, d=(2+sqrt(q)*9)*(.75+.23*sin(7*a));
                double x=d*cos(a), z=d*sin(a), h=d*.68*sin(4*a);
                trail(1,x*.38,y+h*.38,56+z*.38,x,y+h,56+z,.42,LILAC,light);
                spark(0,x,y+h,56+z,.7,0xf1dfff,light);
            }
        }
        glEnd();
        glDisable(GL_TEXTURE_2D);
    }
    private static void magnet(double t, double gain, double age, double load, int mode) {
        int mint = 0x50ff71, lime = 0x53ff21;
        double radius = (.45 + .68 * sqrt(load) + (mode == 0 ? 0 : .26)) * gain;
        double seed = gain * (.35 + 3.3 * ramp(age, 0, 20));
        double end = 10 + 53 * ramp(age, 8, 62) * gain;
        beginDust(FLOW);
        spark(0, 0, 0, 10, seed * 2.8, lime, gain);
        spark(3, 0, 0, 10, seed * 1.35, 0xf2ffe3, gain);
        for (int band = 0; band < 7; band++) {
            double a = band * 2.4 + t * .045;
            for (int k = 0; k < 32; k++) {
                double q = k * TAU / 32, p = q + TAU / 32;
                double r = seed * (.84 + .1 * sin(t*.09 + band));
                trail(1, r*cos(q)*cos(a), r*cos(q)*sin(a), 10+r*sin(q),
                    r*cos(p)*cos(a), r*cos(p)*sin(a), 10+r*sin(p), .73, lime, gain * .89);
            }
        }
        for (int i = 0; i < 6; i++) {
            double angle = i * TAU / 6;
            double z = 20.5 + 5 * i;
            double light = gain * ramp(end, z - 4, z + 1);
            for (int k = 0; k < 32; k++) {
                double a = k * TAU / 32, b = a + TAU / 32;
                double q = .5 + .45 * sin(3 * a + t * .14 + i);
                trail(2, 4.33*cos(a), 4.33*sin(a), z, 4.33*cos(b), 4.33*sin(b), z,
                    .45 + q * .27, mint, light * q);
            }
            for (int k = 0; k < 12; k++) {
                double q = k / 12., a = angle + q * q * 2 + sin(t*.2) * q * .3;
                double r = 6.2 * (1 - q) * gain;
                spark(0, r*cos(a), r*sin(a), 10 + q, .85 * gain, mint, gain * (.65 + .32*cos(t*.4+k)));
            }
        }
        for (int i = 0; i < 80; i++) {
            double z = 10 + i * .67;
            if (z >= end) break;
            double next = min(end, z + .67), a = z * .73 - t * .46;
            double r = radius * (1 + .09*sin(2*a) + .6*ramp(z,49,63));
            trail(2,0,0,z,0,0,next,r*2.75,lime,.83*gain);
            trail(2,0,0,z,0,0,next,r*.68,0xffffff,gain);
            for (int side = -1; side <= 1; side += 2) {
                double b = a + (next-z)*.73;
                trail(1,side*r*cos(a),side*r*sin(a),z,side*r*cos(b),side*r*sin(b),next,.38*radius,mint,gain);
            }
        }
        for (int i = 0; i < 58; i++) {
            double q = (i*.618 + t*.027) % 1, z = 11 + q*50;
            if (z > end) continue;
            double a = i*2.4 + q*5, r = radius * (1.2 + .3*sin(i));
            trail(1,r*cos(a),r*sin(a),z,r*cos(a-.14),r*sin(a-.14),z-1.9,.16,0xe1ffb7,gain);
            if (mode != 0 && i%2==0) {
                double curl = (q*5)%1, w = 4.4*(1-curl) + .35;
                trail(1,w*cos(a),w*sin(a),z,(w+.5)*cos(a-.3),(w+.5)*sin(a-.3),z-.6,.31,
                    mode == 21 ? 0xffd875 : mint, gain);
            }
        }
        if (load > .7 && end > 48) for (int i=0; i<2; i++) {
            double a = floor(t/3)*2.4 + i*PI, z = 20 + 5 * (floor(t/5) % 6);
            for (int k=0; k<7; k++) {
                double r = 1 + k*.5;
                trail(2,r*cos(a),r*sin(a),z+.38*sin(k*5),(r+.5)*cos(a),(r+.5)*sin(a),
                    z+.38*sin((k+1)*5),.24,0xebffcb,gain*.8);
            }
        }
        if (end > 51) for (int i=0; i<2; i++) {
            double q = (t*.035 + i*.5)%1, z = 51 + q*12;
            if (z > end) continue;
            double r = 2 + 8*q;
            for (int k=0; k<48; k++) {
                double a=k*TAU/48, b=a+TAU/48;
                trail(2,r*cos(a),r*sin(a),z,r*cos(b),r*sin(b),z,.91,mint,gain*(1-q));
            }
        }
        glEnd();
        glDisable(GL_TEXTURE_2D);
    }

    private static void aftermath(int radius,double t,boolean reduced) {
        double front=radius*min(1,1-pow(max(0,1-t/24),2));
        double fade=max(0,1-t/240),burst=max(0,1-t/38),flash=reduced?.25:1;
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
        globe(front,0x160823,.065*fade+.54*burst,20);
        glBlendFunc(GL_SRC_ALPHA,GL_ONE);
        if (t<8) globe(7+2*t,0xe3baff,(1-t/8)*flash,8);
        for (int j=0;j<3;j++) {
            glRotated(61,1,.2,.55);
            arc(front,0,t*.003,TAU,1.2,0xa471ff,.12*fade+.73*burst);
            for (int i=0;i<11;i++) {
                double a=TAU*i/11+t*.003, h=sin(i*3.7)*front*.14;
                ray(front*cos(a),0,front*sin(a),front*cos(a+.08),h,front*sin(a+.08),.54,LILAC,.51*fade);
                if (t<35) bead(front*cos(a)*1.08,h*2,front*sin(a)*1.08,.9,ICE,burst);
            }
        }
    }
}
