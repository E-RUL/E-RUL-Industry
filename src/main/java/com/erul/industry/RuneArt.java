package com.erul.industry;

import static java.lang.Math.*;
import org.lwjgl.opengl.GL11;

/** Thin concentric inscriptions drawn at the actual display scale. */
final class RuneArt {
    private static final double TAU=2*PI;
    private static void ink(int color) {
        GL11.glColor4ub((byte)(color>>16),(byte)(color>>8),(byte)color,(byte)(color>>24));
    }
    private static void line(double x,double y,double u,double v,double w){
        double f=w*.5/hypot(u-x,v-y),a=(y-v)*f,b=(u-x)*f;
        GL11.glVertex2d(x+a,y+b); GL11.glVertex2d(u+a,v+b);
        GL11.glVertex2d(u-a,v-b); GL11.glVertex2d(x-a,y-b);
    }
    private static void ray(double a,double r,double b,double s,double width){
        line(cos(a)*r,sin(a)*r,cos(b)*s,sin(b)*s,width);
    }
    private static void circle(double radius,double w){
        for(int i=0;i<96;i++)ray(TAU*i/96,radius,TAU*(i+1)/96,radius,w);
    }
    private static void rune(int i) {
        line(0,-3,0,3,.69);
        line(0,-3,1.7,-1,.69);
        line(0,3,-1.7,1,.69);
        if((i&1)!=0)line(-1.7,-1,0,-3,.69);
        if((i&2)!=0)line(1.7,1,0,3,.69);
        if((i&4)!=0)line(-1.7,1,1.7,-1,.69);
        else line(-1.7,-1,1.7,1,.69);
    }
    static void tree(int x,int y,double phase,boolean inverted){
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();GL11.glTranslated(x,y,0);
        GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glRotated(phase,0,0,1);
        GL11.glBegin(GL11.GL_QUADS);ink(inverted?0xfff55249:0xffdbb671);
        circle(23,.45);circle(21,.32);
        for(int i=0;i<48;i++)ray(i*TAU/48,22,i*TAU/48,i%4==0?24:23,.5);
        GL11.glEnd();GL11.glRotated(-phase,0,0,1);
        GL11.glScaled(2.17,inverted?2.17:-2.17,1);
        GL11.glBegin(GL11.GL_QUADS);
        for(int[] pair:EdenRenderer.links){
            double[] a=EdenRenderer.nodes[pair[0]],b=EdenRenderer.nodes[pair[1]];
            line(a[0],a[1],b[0],b[1],.24);
        }
        GL11.glEnd();
        for(double[] node:EdenRenderer.nodes){
            GL11.glPushMatrix();GL11.glTranslated(node[0],node[1],0);
            GL11.glBegin(GL11.GL_QUADS);ink(0xff291515);circle(.92,1.5);
            ink(inverted?0xffff7754:0xffffce71);circle(.96,.29);circle(.27,.4);
            GL11.glEnd();GL11.glPopMatrix();
        }
        GL11.glPopMatrix();GL11.glPopAttrib();
    }
    static void draw(int x,int y,double radius,double angle,boolean dim) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glTranslated(x,y,0);GL11.glScaled(radius/36,radius/36,1);
        GL11.glRotated(angle,0,0,1);
        GL11.glBegin(GL11.GL_QUADS);
        ink(dim?0x604c341b:0xff946034);
        circle(35,.62);circle(33,.47);circle(25,.68);
        for(int i=0;i<72;i++)ray(i*TAU/72,34,i*TAU/72,i%3==0?36:35,.62);
        GL11.glEnd();
        for(int i=0;i<24;i++){
            GL11.glPushMatrix();GL11.glRotated(i*15,0,0,1);GL11.glTranslated(0,-29,0);
            GL11.glBegin(GL11.GL_QUADS);ink(dim?0x68583d22:0xffedb35f);rune(i);GL11.glEnd();GL11.glPopMatrix();
        }
        GL11.glRotated(-angle*1.8,0,0,1);
        GL11.glBegin(GL11.GL_QUADS);
        ink(dim?0x604d321b:0xffe2a555);
        circle(21,.62);circle(9,.7);
        for(int i=0;i<6;i++) {
            double a=TAU*i/6;
            ray(a,23,a+TAU/3,23,.8);
            ray(a,19,a+TAU/3,19,.4);
            ray(a,21,a,25,1);
        }
        if(!dim){
            ink(0xffb13b2d);
            for(int i=0;i<4;i++)ray(i*PI/2,i%2==0?4:7,(i+1)*PI/2,i%2==0?7:4,2.8);
            ink(0xffffcb74);line(-2,0,0,-5,1.1);line(0,-5,2,0,1.1);
        }
        GL11.glEnd();GL11.glPopMatrix();GL11.glPopAttrib();
    }
}
