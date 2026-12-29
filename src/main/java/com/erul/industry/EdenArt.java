package com.erul.industry;

import java.awt.Color;
import java.awt.RadialGradientPaint;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;

/** All coordinates are GUI units. One soft sprite supplies both stroke coverage and bloom. */
final class EdenArt {
    private static final long START=System.nanoTime();
    private static final double TAU=2*PI;
    private final PanelTexture glow=new PanelTexture();
    private double time;
    private int metal,shine,ember,ground;
    private boolean dark;
    private int panelHeight;
    private static final int N=96;
    private final double[] cs=new double[N+1],sn=new double[N+1];
    EdenArt(){
        for(int i=0;i<=N;i++){cs[i]=cos(TAU*i/N);sn[i]=sin(TAU*i/N);}
    }

    private void begin(){
        glow.bind();
        glBegin(GL_QUADS);
    }
    private static void color(int rgb,double a){
        glColor4f((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f,(float)a);
    }
    private static void point(double x,double y){
        glTexCoord2f(.5f,.5f);glVertex2d(x,y);
    }
    private static void rect(double x,double y,double w,double h){
        point(x,y);point(x+w,y);point(x+w,y+h);point(x,y+h);
    }
    private static void spot(double x,double y,double r,int rgb,double opacity){
        color(rgb,opacity);
        glTexCoord2f(0,0);glVertex2d(x-r,y-r);
        glTexCoord2f(1,0);glVertex2d(x+r,y-r);
        glTexCoord2f(1,1);glVertex2d(x+r,y+r);
        glTexCoord2f(0,1);glVertex2d(x-r,y+r);
    }
    private static void line(double x,double y,double X,double Y,double width){
        double u=X-x,v=Y-y,len=sqrt(u*u+v*v);
        if(len<.0001)return;
        double dx=-v*width/len,dy=u*width/len;
        glTexCoord2f(.5f,0);glVertex2d(x+dx,y+dy);
        glTexCoord2f(.5f,0);glVertex2d(X+dx,Y+dy);
        glTexCoord2f(.5f,1);glVertex2d(X-dx,Y-dy);
        glTexCoord2f(.5f,1);glVertex2d(x-dx,y-dy);
    }
    private static void arc(double x,double y,double r,double a,double span,int n,double width){
        double c=cos(span/n),s=sin(span/n),u=r*cos(a),v=r*sin(a);
        for(int i=0;i<n;i++){
            double p=c*u-s*v,q=s*u+c*v;
            line(x+u,y+v,x+p,y+q,width);u=p;v=q;
        }
    }
    // A folded blade, with a lit rib down its length.
    private void leaf(double x,double y,double dx,double dy,double alpha){
        double u=x+.44*dx,v=y+.44*dy;
        color(metal,alpha);
        point(x,y);point(u-.21*dy,v+.21*dx);point(x+dx,y+dy);point(u,v);
        color(shine,alpha*.55);
        point(x,y);point(u,v);point(x+dx,y+dy);point(u+.16*dy,v-.16*dx);
        color(metal,alpha*.86);line(x,y,x+dx,y+dy,.38);
    }
    private void core(double x,double y,double r,double power){
        double w=.68*r;
        spot(x,y,2.35*r,ember,.32*power);
        color(dark?0x9b062e:0xa75811,power);
        point(x,y-r);point(x+w,y);point(x,y+r);point(x-w,y);
        color(dark?0xff364d:0xffb322,power);
        point(x,y-r);point(x+w,y);point(x,y+.19*r);point(x-w,y);
        color(0xffedb3,power);
        point(x,y-r);point(x,y+.19*r);point(x-w,y);point(x-w,y);
        color(shine,.92*power);
        point(x,y+.19*r);point(x+w,y);point(x,y+r);point(x,y+r);
        spot(x-.13*r,y-.26*r,.57*r,0xfff7d4,power);
    }
    private void drop(double x,double y,double u,double v,double r,double power){
        spot(x,y,2.6*r,ember,.38*power);
        color(ember,power);
        point(x-1.8*r*u,y-1.8*r*v);point(x-r*v,y+r*u);
        point(x+.8*r*u,y+.8*r*v);point(x+r*v,y-r*u);
        spot(x,y,r,0xff7256,power);spot(x-.21*r,y-.23*r,.52*r,0xffedc1,power);
    }
    private void crest(int mode){
        double pulse=.5+.5*sin(2.6*time);
        if(mode==2){
            for(int j=0;j<2;j++){
                double radius=5.5+2*j;
                for(int i=0;i<4;i++){
                    double a=i*PI/2+(j==0?.32:-.21)*time;
                    color(j==0?shine:metal,.9);
                    arc(183,15,radius,a,1.25,10,.58);
                    for(int k=0;k<4;k++){
                        double u=cos(a+.31*k),v=sin(a+.31*k);
                        line(183+u*radius,15+v*radius,183+u*(radius-.95),15+v*(radius-.95),.43);
                    }
                }
                int side=j*2-1;
                color(metal,.87);
                line(183+side*8,15,183+side*15,15,.55);
                core(183+side*12,15,1.9,.7+.25*pulse);
            }
            core(183,15,3.3+.64*pulse,1);
            return;
        }
        if(dark){
            for(int side=-1;side<=1;side+=2){
                double x=183,y=15;
                for(int i=1;i<=12;i++){
                    double u=183+side*i*.94,v=15+.85*sin(i*1.15+side)+.26*pulse;
                    color(0xbc2243,.62+.27*pulse);line(x,y,u,v,1.18-i*.055);
                    if(i%3==1){
                        double d=side*(i%2==0?1:-1);
                        line(x,y,x+side*1.6,y+d*2,.6);
                        line(x+side*1.6,y+d*2,x+side*3.5,y+d*2.6,.39);
                    }
                    x=u;y=v;
                }
            }
            eye(183,15,6.7,0,0);
        }else{
            double x=166,y=18;
            for(int i=1;i<=30;i++){
                double f=i/30.,u=166+i,v=18-6*f+1.8*sin(6*f)+f*sin(1.37*time+2*f);
                color(metal,.93);line(x,y,u,v,.94-.52*f);
                if(i%5==0){
                    double d=(i%10==0?1:-1)*(4.6+.56*sin(time+i));
                    leaf(u,v,4.2,d,.91);
                    spot(u+2,v+d,1.26,shine,.35+.26*sin(time+i));
                }
                x=u;y=v;
            }
            leaf(x,y,3.8,-2.1,.92);
        }
    }

    // Single continuous sheet behind all controls. The corner cuts match the cached border.
    void paper(IndustryScreen p,long now,int previous,float blend){
        time=(now-START)*1e-9;
        dark=p.mode==1;
        metal=dark?0xf04a61:p.mode==2?0xdfae55:0x99600c;
        shine=dark?0xffc28c:p.mode==2?0xffdd96:0xc38011;
        ember=dark?0xff1e4e:p.mode==2?0xff5741:0xe69d24;
        ground=p.face.getRGB();
        glow.update("radial",32,32,2,g->{
            g.setPaint(new RadialGradientPaint(16,16,16,new float[]{0,.19f,.36f,.61f,1},
                new Color[]{Color.WHITE,Color.WHITE,new Color(255,255,255,172),
                    new Color(255,255,255,55),new Color(255,255,255,0)}));
            g.fillRect(0,0,32,32);
        });
        int h=panelHeight=p.H;
        begin();
        try{
            int paper=p.paper.getRGB();
            int base=previous==1?0x170e15:0xfbfaf6;
            if(blend<1)paper=blend(base,paper,blend);
            color(paper,1);
            point(8,0);point(300,0);point(304,4);point(4,4);
            point(4,4);point(315,4);point(315,8);point(0,8);
            rect(0,8,315,h-17);
            point(0,h-9);point(315,h-9);point(311,h-5);point(0,h-5);
            point(10,h-5);point(311,h-5);point(307,h-1);point(14,h-1);
            if(p.mode==2)return;
            spot(76,h*.46,72,ember,.061);
            spot(226,h-84,81,metal,.054);
            // The first section lies on a straight edge of the cut polygon.
            // Its tangent points inward, so the full flared base meets the border.
            tendril(0,17, 26,17, 7,h*.30, 8,h*.51,0);
            tendril(0,h*.59, 22,h*.59, 28,h*.68, 8,h*.76,6);
            tendril(315,h*.24, 282,h*.24, 302,h*.39, 307,h*.55,7);
            tendril(0,h-19, 38,h-19, 28,h-82, 107,h-76,1);
            tendril(315,h-34, 286,h-34, 308,h*.63, 271,h*.48,2);
            tendril(265,0, 265,24, 222,8, 165,16,3);
            tendril(280,h-1, 280,h-29, 187,h-8, 180,h-51,4);
            tendril(45,h-1, 45,h-25, 102,h-12, 151,h-19,8);
            tendril(0,h*.84, 30,h*.84, 20,h*.50, 102,h*.46,5);
            if(dark){
                eye(6.2,h*.51,5.1,1.35,1);
                eye(308.9,h-38,5.7,1.28,2);
                eye(180,h-51,4.2,-1.4,3);
            }
            // Feather the paper over unboxed text. The perimeter stays visible;
            // even an eye at maximum aperture cannot run through a number.
            veil(28,5,244,28,paper,.86);
            if(p.D>0)veil(14,p.B,302,p.I-6,paper,.83);
            veil(184,p.I-2,303,h-26,paper,.90);
        }finally{glEnd();}
    }
    private static int blend(int a,int b,float q){
        int rgb=0;
        for(int n=0;n<=16;n+=8)rgb|=round((a>>n&255)*(1-q)+(b>>n&255)*q)<<n;
        return rgb;
    }
    private static void veil(double l,double t,double r,double b,int paper,double opacity){
        color(paper,opacity);rect(l,t,r-l,b-t);
        point(l,t);point(l,b);color(paper,0);point(l-4,b);point(l-4,t);
        point(r+4,t);point(r+4,b);color(paper,opacity);point(r,b);point(r,t);
        point(l,b);point(r,b);color(paper,0);point(r,b+3);point(l,b+3);
        point(l,t-3);point(r,t-3);color(paper,opacity);point(r,t);point(l,t);
    }
    // Texture coordinates across the ribbon feather both edges. Only the
    // outside vertices are clipped to the paper. The spline itself is untouched.
    private void edge(double x,double y,double uv){
        y=max(0,min(panelHeight-1,y));
        double left=y<8?8-y:y>panelHeight-5?10+y-(panelHeight-5):0;
        double right=y<4?300+y:min(315,306+panelHeight-y);
        glTexCoord2d(.5,uv);glVertex2d(max(left,min(right,x)),y);
    }
    private void strip(double x,double y,double u,double v,double X,double Y,double U,double V){
        edge(x-u,y-v,0);edge(x+u,y+v,1);
        edge(X+U,Y+V,1);edge(X-U,Y-V,0);
    }
    private void ribbon(double x,double y,double u,double v,double X,double Y,double U,double V){
        color(dark?0x790f2c:metal,dark?.68:.43);
        strip(x,y,u,v,X,Y,U,V);
        color(dark?0xf03750:shine,dark?.30:.47);
        strip(x+.31*u,y+.31*v,u*.19,v*.19,X+.31*U,Y+.31*V,U*.19,V*.19);
    }
    private void curl(double x,double y,double angle,double r,double side){
        double u=-sin(angle)*r*.17,v=cos(angle)*r*.17;
        for(int i=1;i<=15;i++){
            double q=i/15.,a=angle+side*q*(2.2+2.7*q),w=r*.17*(1-q);
            double X=x+cos(a)*r*.085,Y=y+sin(a)*r*.085,U=-sin(a)*w,V=cos(a)*w;
            ribbon(x,y,u,v,X,Y,U,V);
            x=X;y=Y;u=U;v=V;
        }
    }
    private void tendril(double x,double y,double a,double b,double c,double d,double X,double Y,int seed){
        double t=time*(.29+seed*.019)+seed*2.51;
        c+=6*cos(t);d+=5*sin(.85*t);
        double lastX=x,lastY=y,oldU=0,oldV=0;
        for(int j=0;j<=48;j++){
            // Denser sampling at the flare. Analytic tangents give adjacent
            // quads exactly the same normal and width at their shared vertices.
            double q=j/48.,f=q*(.55+.45*q),g=1-f;
            double px=g*g*g*x+3*g*g*f*a+3*g*f*f*c+f*f*f*X;
            double py=g*g*g*y+3*g*g*f*b+3*g*f*f*d+f*f*f*Y;
            double dx=g*g*(a-x)+2*g*f*(c-a)+f*f*(X-c);
            double dy=g*g*(b-y)+2*g*f*(d-b)+f*f*(Y-d);
            double len=max(.001,sqrt(dx*dx+dy*dy)),u=dx/len,v=dy/len;
            double flare=1/(1+32*f);
            double width=(dark?2.76:1.14)*g+(dark?6.4:4.4)*flare*flare+(dark?.53:.28);
            double U=-v*width,V=u*width;
            if(j>0)ribbon(lastX,lastY,oldU,oldV,px,py,U,V);
            if(j%7==5){
                double side=(j%14==5?1:-1),r=(3+5*g)*(1+.15*cos(t+j));
                if(dark)curl(px,py,atan2(v,u)+side*.58,r,side);
                else{
                    double ax=(u-v*side)*r*.71,ay=(v+u*side)*r*.71;
                    if(px+ax>2&&px+ax<313&&py+ay>9&&py+ay<panelHeight-10)
                        leaf(px,py,ax,ay,.36);
                }
            }
            if(j==48)curl(px,py,atan2(v,u),dark?3.1:1.65,seed%2==0?1:-1);
            lastX=px;lastY=py;oldU=U;oldV=V;
        }
    }
    private void eye(double x,double y,double r,double roll,int seed){
        double c=cos(roll),s=sin(roll),phase=time*(.44+seed*.047)+2.28*seed;
        double open=1-.98*pow(max(0,cos(phase)),225),power=seed==0?.88:.28+.08*sin(.81*phase);
        if(seed==0)open*=.76+.14*cos(time*2.6);
        double dx=r*.19*sin(phase*.72),dy=.06*r*cos(phase)*open;
        spot(x,y,r*1.36,0x970d35,power*.44);
        for(int i=0;i<16;i++){
            double a=(i-8)*.125,b=a+.125;
            double h=.39*(1-a*a)*r*open,k=.39*(1-b*b)*r*open;
            double u=x+c*r*a,v=y+s*r*a,U=x+c*r*b,V=y+s*r*b;
            color(0x130411,.75);
            point(u+s*h,v-c*h);point(U+s*k,V-c*k);point(U-s*k,V+c*k);point(u-s*h,v+c*h);
            color(0xd93b4f,power);
            line(u+s*h,v-c*h,U+s*k,V-c*k,.75);line(u-s*h,v+c*h,U-s*k,V+c*k,.57);
        }
        x+=dx*c-dy*s;y+=dx*s+dy*c;
        spot(x,y,r*.46*open,0xfa254c,power);
        color(0x220410,.82);line(x-s*r*.29*open,y+c*r*.29*open,x+s*r*.29*open,y-c*r*.29*open,.85);
        spot(x-.8,y-.9,.67,0xff9986,open*power);
    }


    void emblem(IndustryScreen p,long now){
        time=(now-START)*1e-9;
        begin();
        try{
            if(p.crestVisible())crest(p.mode);
            if(p.meterVisible()){
                double progress=p.meter()*35;
                for(int i=0;i<35;i++){
                    color(p.edge.getRGB(),.67);rect(18+i*5,p.B-8,4,2);
                    if(progress>i){color(p.tint.getRGB(),1);rect(18+i*5,p.B-8,4*min(1,progress-i),2);}
                }
            }
        }finally{glEnd();}
        if(p.heroKind<0)return;
        double height=p.B-40,scale=height/68.;
        glPushMatrix();
        try{
            // Dedicated viewport: x=199..304, y=35..B-5. Text ends at x=196.
            glTranslated(251.5,35+height*.5,0);
            glScaled(scale,scale,1);
            begin();
            try{
                // Rising spores or coalescing blood. Fade before wrapping.
                for(int i=0;i<24;i++){
                    double phase=i*.618+time*(.061+i%5*.012),q=phase-floor(phase);
                    double a=(i%2==0?1:-1)*(20+(45/scale-20)*(i*17%23)/23.+1.6*sin(i+q*6));
                    double b=28-56*q,power=sin(PI*q)*(.58+.24*sin(time+i));
                    if(p.mode==2)core(a,b,1.05,power);
                    else if(dark)drop(a*(1-.34*q),b,-.23*signum(a),-1,.92,power);
                    else if(i%3==0)leaf(a,b,1.55*sin(5*q+i),-2.75,power);
                    else{
                        spot(a,b,2.25,ember,.32*power);
                        spot(a,b,.92,metal,power);
                    }
                }
                spot(0,0,33,ember,dark?.17:.105);
                dial(p.heroKind==0);
                if(p.heroKind==0)tree(p.stage);
                else wheel(p.heroKind==2);
            }finally{glEnd();}
        }finally{glPopMatrix();}
    }

    private void dial(boolean tree){
        double spin=time*(dark?-.15:.15);
        for(int i=0;i<8;i++){
            double a=i*TAU/8+spin;
            color(metal,.68);arc(0,0,30.3,a,.66,12,.64);
            color(shine,.76);arc(0,0,31.5,a+.09,.24,5,.45);
            color(metal,.44);arc(0,0,26.3,i*TAU/8-spin,.59,10,.52);
            spot(30.3*cos(a-.064),30.3*sin(a-.064),1.24,shine,.94);
        }
        double c=cos(-spin*1.62),s=sin(-spin*1.62);
        for(int i=0;i<N;i++){
            double u=cs[i]*c-sn[i]*s,v=sn[i]*c+cs[i]*s;
            boolean major=i%8==0;
            double r=major?26.6:i%4==0?27.6:28.35;
            color(metal,major?.92:.57);line(r*u,r*v,u*29.35,v*29.35,major?.78:.43);
            if(major&&!tree){
                color(shine,.91);line(25.4*u-v,25.4*v+u,23.6*u,23.6*v,.53);
                line(23.6*u,23.6*v,25.4*u+v,25.4*v-u,.53);
            }
        }
    }

    // Split the three engraved seals at their depth crossings with the crystal.
    private void seal(int i,boolean near){
        double angle=i==0?.11+.17*sin(time*.38):i==1?.84+.24*cos(time*.33):-.92+.21*sin(time*.43);
        double c=cos(angle),s=sin(angle),a=i==0?39:i==1?26:23;
        double b=a*(i==0?.19+.065*cos(.63*time):i==1?.49+.12*sin(time*.44):.33+.13*cos(time*.55));
        double speed=i==0?.51:i==1?-.73:.86,phase=time*speed+i*2.39;
        double opacity=near?.91:.43;
        // The two zero-depth points are always vertices, including during a spin.
        for(int j=near?0:48;j<(near?48:96);j++){
            double x=a*c*cs[j]-b*s*sn[j],y=a*s*cs[j]+b*c*sn[j];
            double X=a*c*cs[j+1]-b*s*sn[j+1],Y=a*s*cs[j+1]+b*c*sn[j+1];
            color(i==1?ember:metal,opacity);line(x,y,X,Y,near?.73:.49);
            color(shine,opacity*.73);
            line(x*.91,y*.91,X*.91,Y*.91,.48);
        }
        double cp=cos(phase),sp=sin(phase);
        for(int j=0;j<N;j+=2){
            double u=cs[j]*cp-sn[j]*sp,v=sn[j]*cp+cs[j]*sp;
            if((v>0)!=near)continue;
            double x=u*a*c-v*b*s,y=u*a*s+v*b*c;
            double dx=-v*a*c-u*b*s,dy=-v*a*s+u*b*c,l=sqrt(dx*dx+dy*dy);
            double nx=dy/l,ny=-dx/l;
            if(j%4!=0){
                color(metal,opacity*.86);
                line(x,y,x-.91*nx,y-.91*ny,.47);
                continue;
            }
            // Engraved lozenges, forked stems and inward binding strokes.
            double r=j%12==0?2.8:1.83;
            color(j%12==0?shine:metal,opacity);
            double mx=x+nx*r*.5,my=y+ny*r*.5;
            line(x,y,mx-ny,my+nx,.54);line(mx-ny,my+nx,x+r*nx,y+r*ny,.54);
            if(j%12!=4){
                line(x,y,mx+ny,my-nx,.51);line(mx+ny,my-nx,x+r*nx,y+r*ny,.51);
            }
            if(j%12!=8)line(x-.86*nx,y-.86*ny,mx,my,.52);
        }
        double f=phase*1.63,u=cos(f),v=sin(f);
        if((v>0)==near){
            double dx=-v*a*c-u*b*s,dy=-v*a*s+u*b*c;
            double l=copySign(sqrt(dx*dx+dy*dy),speed);
            drop(a*c*u-b*s*v,a*s*u+b*c*v,dx/l,dy/l,1.76,opacity);
        }
    }
    private void wheel(boolean matrix){
        for(int i=0;i<8;i++){
            double a=-time*.19+i*PI/4;
            color(metal,.53);arc(0,0,19.4,a,.59,9,.66);
            core(19.4*cos(a-.09),19.4*sin(a-.09),1.24,.81);
            if(matrix)arc(11*cos(a),11*sin(a),8,a,TAU,28,.43);
        }
        for(int i=0;i<3;i++)seal(i,false);
        crystal();
        for(int i=0;i<3;i++)seal(i,true);
    }
    private final double[] px=new double[14],py=new double[14],pz=new double[14];
    private void crystal(){
        double tilt=.18+.19*sin(time*.82),roll=.13*sin(time*.67);
        double ca=cos(tilt),sa=sin(tilt),cb=cos(roll),sb=sin(roll);
        spot(0,0,20,ember,.29+.12*sin(time*1.62));
        for(int i=0;i<14;i++){
            double a=i*PI/3-time*.97;
            double x=i>=12?0:7.65*cos(a),z=i>=12?0:7.65*sin(a);
            double y=i==12?-14:i==13?14:i<6?-.85:.85;
            double h=ca*y-sa*z;
            px[i]=cb*x-sb*h;py[i]=sb*x+cb*h;pz[i]=sa*y+ca*z;
        }
        for(int i=0;i<6;i++){
            int j=(i+1)%6;
            facet(12,i,j,false);facet(13,j+6,i+6,false);
            facet(i,i+6,j+6,true);facet(i,j+6,j,true);
        }
    }
    private void facet(int i,int j,int k,boolean band){
        double ux=px[j]-px[i],uy=py[j]-py[i],uz=pz[j]-pz[i];
        double vx=px[k]-px[i],vy=py[k]-py[i],vz=pz[k]-pz[i];
        double x=uy*vz-uz*vy,y=uz*vx-ux*vz,z=ux*vy-uy*vx;
        if(z<=0)return;
        double len=sqrt(x*x+y*y+z*z);x/=len;y/=len;z/=len;
        double key=max(0,-.61*x-.63*y+.47*z),rim=max(0,.72*x+.38*y+.54*z);
        double spec=pow(max(0,-.45*x-.41*y+.79*z),20),f=min(1,.08+.87*key+.48*pow(rim,6));
        if(band)glColor4d(.65+.35*z,.11+.55*z*z,.18+.32*z*z,1);
        else glColor4d(.31+.69*f,.015+.19*f+.53*spec,.115+.21*f+.32*spec,1);
        point(px[i],py[i]);point(px[k],py[k]);point(px[j],py[j]);point(px[j],py[j]);
        if(band)return;
        color(0xffcf99,.12+.43*key+.21*spec);
        point(px[i],py[i]);point(px[j],py[j]);point(px[j]+(px[k]-px[j])*.23,py[j]+(py[k]-py[j])*.23);point(px[i],py[i]);
        color(0xffedb8,.37+.58*key);line(px[i],py[i],px[j],py[j],.52);
        if(spec>.02){
            spot(.31*px[i]+.69*px[j],.31*py[i]+.69*py[j],3.2,0xffd79d,.64*spec);
            color(0xfff3cc,spec);
            line(.6*px[i]+.4*px[j],.6*py[i]+.4*py[j],px[j],py[j],.86);
        }
        line(px[j],py[j],px[k],py[k],.32);
    }


    private static final int[][] NODES={{0,-20},{12,-13},{-12,-13},{12,-3},{-12,-3},{0,0},{12,8},{-12,8},{0,11},{0,21}};
    private static final int[][] PATHS={{0,1},{0,2},{0,5},{1,2},{1,3},{1,5},{2,4},{2,5},{3,4},{3,5},{3,6},
        {4,5},{4,7},{5,6},{5,7},{5,8},{6,7},{6,8},{7,8},{6,9},{7,9},{8,9}};
    private boolean lit(int n,int stage){return n==9||n<4+stage*2;}
    private void tree(int stage){
        int flip=dark?-1:1;
        for(int i=-1;i<=1;i++){
            double x=i*12,h=i==0?26:21;
            color(metal,.3);line(x,-h,x,h,.54);
            for(int j=-1;j<=1;j+=2){
                line(x-1.8,h*j,x+1.8,h*j,.56);
                line(x-.93,(h+1)*j,x+.93,(h+1)*j,.48);
            }
        }
        for(int i=0;i<PATHS.length;i++){
            int a=PATHS[i][0],b=PATHS[i][1];
            double x=NODES[a][0],y=flip*NODES[a][1],u=NODES[b][0]-x,v=flip*NODES[b][1]-y;
            double len=sqrt(u*u+v*v),dx=-.46*v/len,dy=.46*u/len;
            boolean active=lit(a,stage)&&lit(b,stage);
            color(metal,active?.92:.49);
            line(x+dx,y+dy,x+u+dx,y+v+dy,.43);
            line(x-dx,y-dy,x+u-dx,y+v-dy,.43);
            if(active){
                trace(x+dx,y+dy,u,v,i*1.723+time*(.41+i%5*.053));
                trace(x+u-dx,y+v-dy,-u,-v,i*.917+.32+time*(.32+i%7*.051));
            }
        }
        for(int i=0;i<NODES.length;i++)node(i,NODES[i][0],flip*NODES[i][1],lit(i,stage));
    }
    private void trace(double x,double y,double u,double v,double phase){
        double t=phase-floor(phase);
        double pulse=sin(PI*t),a=max(0,t-.13),b=min(1,t+.13);
        color(ember,.73*pulse);
        line(x+u*a,y+v*a,x+u*b,y+v*b,1.23);
        spot(x+u*t,y+v*t,1.87,shine,.68*pulse);
        spot(x+u*t,y+v*t,.82,0xfff1c4,pulse);
    }
    private void node(int i,double x,double y,boolean active){
        boolean major=i==0||i==5||i==9;
        double r=major?3.96:2.84;
        // Opaque inlay hides crossing strokes, even at dormant stations.
        color(ground,1);
        for(int j=0;j<24;j++){
            int a=j*4,b=a+4;
            point(x,y);point(x+r*cs[a],y+r*sn[a]);point(x+r*cs[b],y+r*sn[b]);point(x,y);
        }
        double f=.5+.5*sin(time*(1.42+.085*i)+i*2.31);
        color(metal,active?.98:.65);
        arc(x,y,r,0,TAU,28,major?.77:.56);
        color(active?shine:metal,active?.94:.51);
        arc(x,y,r*.69,0,TAU,20,.42);
        if(major)for(int j=0;j<4;j++){
            double a=PI*j/2+.18;
            arc(x,y,r+.73,a+.12,.96,6,.39);
            spot(x+r*cos(a-.18),y+r*sin(a-.18),.89,shine,.87);
        }
        if(!active)return;
        spot(x,y,r*(1.3+.51*f),ember,.38+.21*f);
        double beat=pow(.5+.5*sin(time*2.85-.28*i),5);
        double size=major?.59+.13*beat:.51+.06*f;
        if(major)spot(x,y,r*(1.22+.42*beat),ember,.32*beat);
        core(x,y,r*size,1);
    }
}
