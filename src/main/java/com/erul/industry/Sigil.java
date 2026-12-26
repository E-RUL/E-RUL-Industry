package com.erul.industry;

import java.awt.*;
import java.awt.geom.*;
import static java.lang.Math.*;

/** Geometry in local GUI units, independent of the player's GUI scale. */
final class Sigil {
    static void line(Graphics2D g,double... xy){
        Path2D p=new Path2D.Double();p.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);g.draw(p);
    }
    static void ring(Graphics2D g,double r){g.draw(new Ellipse2D.Double(-r,-r,r*2,r*2));}
    static void jewel(Graphics2D g,double r){
        Path2D p=new Path2D.Double();p.moveTo(0,-r);p.lineTo(.64*r,0);p.lineTo(0,r);p.lineTo(-.64*r,0);p.closePath();
        g.setColor(new Color(0xe2ad4e));g.fill(p);g.scale(.69,.69);
        g.setPaint(new GradientPaint((float)-r,0,new Color(0xff5369),(float)r,0,new Color(0x800c26)));g.fill(p);
        g.setColor(new Color(0xffbbb0));line(g,0,-r*.75,-r*.36,0,0,r*.75);g.scale(1/.69,1/.69);
    }
    static void brand(Graphics2D gg,int x,int y,int mode,Color ink,Color metal){
        Graphics2D g=(Graphics2D)gg.create();g.translate(x,y);
        g.setStroke(new BasicStroke(1.45f,1,1));g.setColor(ink);
        for(int i=0;i<2;i++){
            line(g,-3,-5.6,0,-11,6.4,0,9.4,-5.6,2.9,-5.6);
            line(g,-6.4,0,-9.4,-5.6,-5.7,-5.6);g.rotate(PI);
        }
        g.setStroke(new BasicStroke(.8f));g.setColor(metal);
        for(int i=0;i<2;i++){line(g,-11.8,0,-4.5,0,-2.5,-3.5,1.2,-3.5);g.rotate(PI);}
        g.setStroke(new BasicStroke(.35f));
        if(mode==2){ring(g,12);for(int i=0;i<12;i++){line(g,0,11,0,13);g.rotate(PI/6);}}
        else for(int i=0;i<2;i++){line(g,5,3,10,2,8,4,5,3);g.rotate(PI);}
        jewel(g,3.4);g.dispose();
    }
    static void vine(Graphics2D gg,int x,int y,int mode,Color tint){
        Graphics2D g=(Graphics2D)gg.create();g.translate(x,y);g.setColor(tint);g.setStroke(new BasicStroke(.48f));
        if(mode==2){
            line(g,0,0,36,0);
            for(int i=0;i<5;i++){
                g.translate(i==0?4:7,0);double h=i==2?7:4;
                line(g,-2,0,0,-h,2,0,0,h,-2,0);line(g,-2,-h*.5,2,h*.5);
                if(i==2){ring(g,6);jewel(g,4);}
            }
            g.dispose();return;
        }
        for(int i=0;i<10;i++){
            double a=i*3.5,b=3*sin(i*.7);
            line(g,a,b,a+3.5,3*sin((i+1)*.7));
            double s=i%2==0?1:-1;
            line(g,a,b,a+1,b+4*s,a+5,b+7*s,a+3,b+3*s,a,b);
            if(mode==1)line(g,a+1,b+4*s,a-1,b+6*s);
        }
        g.dispose();
    }
    static void orbit(Graphics2D gg,double r,double angle,Color c,int n){
        Graphics2D g=(Graphics2D)gg.create();g.rotate(angle);g.setColor(c);
        g.setStroke(new BasicStroke(.58f));ring(g,r);ring(g,r-3.5);
        for(int i=0;i<n;i++){
            line(g,0,r-.6,i%3-1,r-2.8);
            if(i%2==0)line(g,-1,r-2,1,r-1,1,r-2.8);
            if(i%6==0)line(g,0,r+2,0,r-5);
            g.rotate(2*PI/n);
        }
        g.dispose();
    }
    static Color alpha(Color c,double opacity){
        return new Color(c.getRed(),c.getGreen(),c.getBlue(),(int)(255*max(0,min(1,opacity))));
    }
    static Graphics2D local(Graphics2D g,double x,double y,double angle,double scale){
        Graphics2D b=(Graphics2D)g.create();b.translate(x,y);b.rotate(angle);b.scale(scale,scale);return b;
    }
    static void stroke(Graphics2D g,double w){g.setStroke(new BasicStroke((float)w,1,1));}
    static void dot(Graphics2D g,double x,double y,double r){
        g.fill(new Ellipse2D.Double(x-r,y-r,2*r,2*r));
    }
    static void light(Graphics2D g,Color c,double x,double y,double r,double opacity){
        g.setPaint(new RadialGradientPaint((float)x,(float)y,(float)r,new float[]{0,.4f,1},
            new Color[]{alpha(c,opacity),alpha(c,opacity*.4),alpha(c,0)}));
        dot(g,x,y,r);
    }
    static void spark(Graphics2D g,double x,double y,double r,Color c){
        light(g,c,x,y,r*2.7,.42);g.setColor(c);
        Path2D p=new Path2D.Double();p.moveTo(x-r,y);p.lineTo(x-.19*r,y-.17*r);p.lineTo(x,y-1.6*r);
        p.lineTo(x+.19*r,y-.17*r);p.lineTo(x+r,y);p.lineTo(x+.19*r,y+.17*r);p.lineTo(x,y+1.6*r);
        p.lineTo(x-.19*r,y+.17*r);p.closePath();g.fill(p);
    }
    static void leaf(Graphics2D a,double x,double y,double angle,double h,Color c){
        Graphics2D g=local(a,x,y,angle,h/8);
        Path2D p=new Path2D.Double();p.moveTo(0,0);p.curveTo(-4,-4,0,-6,2,-8);p.curveTo(2,-5,4,-2,0,0);
        g.setColor(alpha(c,.18));g.fill(p);g.setColor(alpha(c,.85));stroke(g,.46);g.draw(p);
        line(g,0,0,1,-4,2,-8);line(g,.7,-3,2,-4);line(g,1,-4,-.4,-5.3);g.dispose();
    }
    static void eye(Graphics2D a,double x,double y,double r,double time,Color red){
        Graphics2D g=local(a,x,y,0,r/10);
        double open=1-.97*pow(max(0,cos(time*1.32)),95);
        light(g,red,0,0,12,.26);stroke(g,.5);
        g.setColor(alpha(red,.8));line(g,-13,0,-10,0,-4,-5,0,-6,4,-5,10,0,13,0);
        line(g,-10,0,-4,5,0,6,4,5,10,0);line(g,-4,5,0,9,4,5);line(g,-4,-5,0,-9,4,-5);
        g.scale(1,open);
        Path2D lid=new Path2D.Double();lid.moveTo(-10,0);lid.quadTo(0,-9.4,10,0);lid.quadTo(0,9.4,-10,0);
        g.setColor(new Color(0x230718));g.fill(lid);g.setColor(red);stroke(g,.82);g.draw(lid);
        g.clip(lid);g.translate(1.7*sin(time*.96),.55*cos(time*1.4));g.setColor(new Color(0xff2f46));dot(g,0,0,4.2);
        g.setColor(new Color(0xffb764));stroke(g,.38);ring(g,3.3);
        g.setColor(new Color(0x25051a));g.fill(new Ellipse2D.Double(-1.15,-4,2.3,8));
        g.setColor(new Color(0xffecd7));dot(g,-1.6,-1.2,.8);g.dispose();
    }
    static void rune(Graphics2D g,int id,double x,double y,double h){
        g.translate(x,y);double w=h*.29;
        switch(id%6){
            case 0:line(g,-w,-h*.4,0,h*.4,w,-h*.4);line(g,0,0,0,-h*.5);break;
            case 1:line(g,0,-h*.5,w,0,0,h*.5,-w,0,0,-h*.5);break;
            case 2:line(g,-w,-h*.4,w,-h*.22,-w,h*.38);line(g,0,-h*.5,0,h*.5);break;
            case 3:line(g,-w,h*.4,-w,-h*.4,w,h*.4,w,-h*.4);break;
            case 4:line(g,-w,0,w,0);line(g,0,-h*.5,0,h*.5,w,h*.3);break;
            default:line(g,-w,-h*.5,w,0,-w,h*.5,-w,-h*.5);
        }
        g.translate(-x,-y);
    }
    static void ribbon(Graphics2D g,int side,double width,double height,double time,Color c,boolean dark){
        Graphics2D b=local(g,0,0,0,1);b.scale(side,1);
        for(int k=0;k<3;k++){
            double end=(width-13)*(1-.14*k),lastX=12,lastY=0;
            for(int i=0;i<=44;i++){
                double u=i/44d,x=12+u*end;
                double y=height*((k-1)*.53 + (.18+.22*u)*sin(u*5+k*2+time*(k+2)*.5+side)+.12*cos(u*11-time));
                if(i>0){
                    double size=(dark?4.2:1.02)*(1.04-u)+.23;
                    stroke(b,size);b.setColor(alpha(c,dark?.64:.78));line(b,lastX,lastY,x,y);
                    if(dark){
                        stroke(b,size*.44);b.setColor(new Color(0x831329));line(b,lastX,lastY,x,y);
                        if(i%3==0){b.setColor(alpha(c,.85));dot(b,x,y+size*.52,.19*size);}
                        if(i%9==0)line(b,x-2,y,x+1,y-3*(1-u),x,y);
                    }else if(i%7==0)leaf(b,x,y,(i%2==0?.75:2.45)+.19*sin(time+i),5.7-2*u,c);
                }
                lastX=x;lastY=y;
            }
            if(k==1&&dark)eye(b,end+6,lastY,6.3,time+side*.36,c);
        }
        b.dispose();
    }
    /** Subtle underlying tracery on the empty margins of the controls. */
    static void ground(Graphics2D gg,int x,int y,int w,int h,int mode,Color c,double time){
        Graphics2D g=(Graphics2D)gg.create();g.clipRect(x+1,y+1,w-2,h-2);
        g.translate(x+w*.75,y+h*.85);g.setComposite(AlphaComposite.SrcOver.derive(mode==0?.105f:.15f));
        double r=max(18,h*.85);
        orbit(g,r,.25*time,c,42);orbit(g,r*.76,-.3*time,c,30);stroke(g,.52);g.setColor(c);
        for(int i=0;i<6;i++){g.rotate(PI/3);line(g,-r*.57,r*.33,0,-r*.66,r*.57,r*.33);}
        if(mode==1)eye(g,0,-r*.25,10,time,c);
        if(mode==0)for(int i=0;i<7;i++)leaf(g,-r-i*5,-sin(i)*4,i%2==0?.82:2.25,10,c);
        g.dispose();
    }
    static void crest(Graphics2D gg,int mode,Color c,double t){
        Graphics2D g=local(gg,19,12,0,1);
        if(mode==1){
            stroke(g,.55);
            for(int s=-1;s<=1;s+=2){
                for(int i=0;i<3;i++){
                    g.setColor(alpha(c,.85-.15*i));
                    g.draw(new CubicCurve2D.Double(4*s,i-1,9*s,-7+i*5,14*s,6*sin(t+i+s),19*s,i*3-3));
                }
            }
            eye(g,0,0,9,t,c);
        }else{
            vine(g,-18,0,mode,c);spark(g,13*cos(t),4*sin(2*t),1.6,c);
        }
        g.dispose();
    }
    // Project two rotating axes of each ring. Paint the far semicircle before the crystal.
    static void belt(Graphics2D g,double t,double r,double roll,double tilt,Color c,boolean front){
        double u=cos(roll),v=sin(roll),k=cos(tilt);
        for(int i=0;i<72;i++){
            double a=t+i*PI/36,b=a+PI/36;
            if((sin(a+PI/72)>0)!=front)continue;
            double ca=cos(a),sa=sin(a),cb=cos(b),sb=sin(b);
            double x=u*ca-v*k*sa,y=v*ca+u*k*sa;
            double xx=u*cb-v*k*sb,yy=v*cb+u*k*sb;
            double scale=r*(1+.105*sa*sin(tilt)),next=r*(1+.105*sb*sin(tilt));
            stroke(g,front?.66:.42);g.setColor(alpha(c,front?.97:.49));
            line(g,x*scale,y*scale,xx*next,yy*next);
            if(r>24)line(g,x*(scale-3.9),y*(scale-3.9),xx*(next-3.9),yy*(next-3.9));
            if(i%3==0&&r>24){
                Graphics2D p=local(g,x*(scale-2),y*(scale-2),atan2(y,x)+PI/2,1);
                stroke(p,.47);rune(p,(i/3)%6,0,0,2.4);p.dispose();
            }else if(i%2==0)line(g,x*scale,y*scale,x*(scale-1.4),y*(scale-1.4));
            if(i%18==0)spark(g,x*scale,y*scale,front?1.65:1,c);
        }
    }
    static void prism(Graphics2D g,double t){
        for(int i=0;i<6;i++){
            double a=t+i*PI/3,b=a+PI/3;
            if(sin(a+PI/6)<0)continue;
            double x=6*cos(a),y=1.8*sin(a),z=6*cos(b),w=1.8*sin(b);
            Path2D p=new Path2D.Double();p.moveTo(0,-11);p.lineTo(x,y);p.lineTo(z,w);p.closePath();
            float f=(float)(.5+.5*cos(a+.3));
            g.setColor(new Color(.76f+f*.24f,.04f+.35f*f,.13f+.24f*f));g.fill(p);
            p.reset();p.moveTo(x,y);p.lineTo(0,11);p.lineTo(z,w);p.closePath();
            g.setColor(new Color(.43f+f*.52f,.02f,.13f+.06f*f));g.fill(p);
            g.setColor(new Color(0xffc479));stroke(g,.36);line(g,0,-11,x,y,0,11,z,w,0,-11);line(g,x,y,z,w);
        }
    }
    static void ritual(Graphics2D g,double t,Color c,Color glow,boolean matrix){
        light(g,glow,0,0,20,.39);
        Graphics2D field=local(g,0,0,t*.4,1);
        orbit(field,22,t*.45,c,36);field.setColor(alpha(c,.56));stroke(field,.55);
        for(int i=0;i<6;i++){
            line(field,-16.1,9.3,0,-18.6,16.1,9.3);
            if(matrix)field.draw(new Ellipse2D.Double(-6,-17,12,17));
            field.rotate(PI/3);
        }
        ring(field,12);field.dispose();
        for(int layer=0;layer<2;layer++){
            boolean near=layer==1;
            belt(g,t*.94,35,.19*sin(t*.65),1.23+.18*cos(t*.73),c,near);
            belt(g,-t*1.32,25,.84+.32*cos(t*.45),1.1+.36*sin(t*.55),glow,near);
            belt(g,t*1.15,24,-.87+.28*sin(t*.55),1.18+.23*cos(t*.81),c,near);
            if(!near){
                Graphics2D crystal=local(g,0,1.1*sin(t*1.7),0,1);
                prism(crystal,t*1.32);crystal.dispose();
            }
        }
    }
    // Ten fixed stations. The 22 links stay in the plane while the outer script turns.
    static final int[][] NODES={{0,-20},{12,-13},{-12,-13},{12,-3},{-12,-3},{0,0},{12,8},{-12,8},{0,11},{0,21}};
    static final int[][] PATHS={{0,1},{0,2},{0,5},{1,2},{1,3},{1,5},{2,4},{2,5},{3,4},{3,5},{3,6},
        {4,5},{4,7},{5,6},{5,7},{5,8},{6,7},{6,8},{7,8},{6,9},{7,9},{8,9}};
    static void tree(Graphics2D a,double t,int stage,boolean dark,Color c,Color highlight,Color base){
        Graphics2D g=local(a,0,0,0,1);
        if(dark)g.scale(1,-1);
        // Reflect all ten stations together. Keep foliage and tendrils outside this disc.
        for(int i=0;i<PATHS.length;i++){
            int[] p=NODES[PATHS[i][0]],q=NODES[PATHS[i][1]];
            stroke(g,.78);g.setColor(alpha(c,.9));line(g,p[0],p[1],q[0],q[1]);
            if(i%2==0){
                double u=(i*.173+t/PI)%1;
                spark(g,p[0]+(q[0]-p[0])*u,p[1]+(q[1]-p[1])*u,1,highlight);
            }
        }
        for(int i=0;i<NODES.length;i++){
            Graphics2D b=local(g,NODES[i][0],NODES[i][1],0,1);
            double r=i==0?4.1:i==5?4:i==9?2.5:2.95;
            b.setColor(base);dot(b,0,0,r+.4);stroke(b,.68);b.setColor(c);ring(b,r);
            if(i<4+stage*2||i==9){
                light(b,highlight,0,0,r*1.75,.48);b.setColor(highlight);dot(b,0,0,r*.53);
                b.setColor(new Color(0xffefb6));dot(b,-.4,-.4,r*.24);
            }else{b.setColor(alpha(c,.65));stroke(b,.35);ring(b,r*.5);}
            if(i==5&&dark)eye(b,0,0,5,t,c);
            b.dispose();
        }
        g.dispose();
    }
    static void paint(Graphics2D a,int w,int h,int kind,int mode,int stage,double t,Color base){
        boolean dark=mode==1;
        Color c=new Color(dark?0xff4856:mode==2?0xefbe65:0xb17b20);
        Color accent=new Color(dark?0xffb455:mode==2?0xf3434b:0xeb9a1e);
        double scale=h/65d,span=w/scale;
        Graphics2D g=local(a,w*.55,h*.5,0,scale);
        light(g,c,0,0,36,.14);
        for(int s:new int[]{-1,1}){
            double length=span*(s<0?.51:.43);
            if(mode!=2)ribbon(g,s,length,25,t*.85,c,dark);
            for(int i=0;i<27;i++){
                double d=(i*.147+t*.05)%1,y=27*sin(i*11+s+2.4*d);
                double x=s*(15+(length-15)*d);
                if(i%5==0)spark(g,x,y,1.25,alpha(c,sin(d*PI)));
                else{g.setColor(alpha(c,.45*sin(d*PI)));dot(g,x,y,.62);}
                if(i%8==0&&!dark&&mode==0)leaf(g,x,y,i+t*.8,4.3,c);
                if(i%6==0&&dark){stroke(g,.66);rune(g,i/6,x,y,4.3);}
            }
        }
        g.setColor(base);dot(g,0,0,30.8);
        light(g,c,0,0,29,.11);
        orbit(g,30.5,(dark?-1:1)*t*.27,c,42);
        if(kind==0){
            Graphics2D halo=local(g,0,0,-t*.42,1);
            halo.setColor(alpha(c,.52));stroke(halo,.5);
            for(int i=0;i<12;i++){
                halo.draw(new Arc2D.Double(-25,-25,50,50,i*30,19,Arc2D.OPEN));
                if(i%3==0)spark(halo,25*cos(i*PI/6),25*sin(i*PI/6),1.4,c);
            }
            halo.dispose();tree(g,t,stage,dark,c,accent,base);
        }else ritual(g,t,c,accent,kind==2);
        g.dispose();
    }
}
