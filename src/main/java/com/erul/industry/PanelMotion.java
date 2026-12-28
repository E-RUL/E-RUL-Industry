package com.erul.industry;

import java.awt.Graphics2D;
import java.util.function.Consumer;
import static org.lwjgl.opengl.GL11.*;
import static com.erul.industry.IndustryScreen.W;

/** Retain two interrupted pages. The new menu always owns hit testing and native slots. */
final class PanelMotion {
    private static final class Sheet {
        final PanelTexture texture=new PanelTexture();
        float x,alpha,startX,startAlpha;
        void snapshot(){startX=x;startAlpha=alpha;}
        void region(float l,float t,float r,float b,float dx,float opacity,int height){
            if(opacity<=0 || t>=b)return;
            l+=Math.max(dx,0);r+=Math.min(dx,0);
            float u=(l-dx)/W,v=t/height,u1=(r-dx)/W,v1=b/height;
            glColor4f(1,1,1,opacity);
            glBegin(GL_QUADS);
            glTexCoord2f(u,v1);glVertex2f(l,b);
            glTexCoord2f(u1,v1);glVertex2f(r,b);
            glTexCoord2f(u1,v);glVertex2f(r,t);
            glTexCoord2f(u,v);glVertex2f(l,t);
            glEnd();
        }
    }
    private final Sheet[] layers={new Sheet(),new Sheet(),new Sheet()};
    private final EdenArt art=new EdenArt();
    private IndustryScreen owner;
    private int count,view,scale,mode,height,previous;
    private long start;
    private float direction;
    private boolean themeChange;
    void close(IndustryScreen screen){if(owner==screen)owner=null;}
    void draw(IndustryScreen screen,CharSequence key,int factor,Consumer<Graphics2D> paint){
        int next=screen.view(),h=screen.H;
        boolean reset=owner!=screen||scale!=factor||height!=h;
        boolean move=!reset && (view!=next||screen.mode!=mode);
        if(reset){
            owner=screen;scale=factor;height=h;count=1;
            layers[0].texture.invalidate();
        }else if(move){
            for(int i=0;i<count;i++)layers[i].snapshot();
            Sheet spare=layers[2];layers[2]=layers[1];layers[1]=layers[0];layers[0]=spare;
            count=Math.min(3,count+1);
            previous=mode;themeChange=screen.mode!=mode;
            direction=themeChange?0:next==0?-9:9;
        }
        view=next;mode=screen.mode;
        Sheet current=layers[0];
        current.texture.update(key,W,h,factor,paint);
        long now=System.nanoTime();
        if(move)start=now;
        float t=count==1?1:Math.min(1,(now-start)/(themeChange?260000000f:175000000f));
        float ease=t*t*(3-2*t);
        if(t==1)count=1;
        current.x=direction*(1-t)*(1-t);current.alpha=ease;
        for(int i=1;i<count;i++){
            Sheet prev=layers[i];
            prev.alpha=prev.startAlpha*(1-ease);
            prev.x=prev.startX-direction*.6f*ease;
        }

        art.paper(screen,now,previous,themeChange?ease:1);
        current.texture.bind();
        if(count==1){
            current.region(0,0,W,h,0,1,h);
        }else{
            // Only Bay changes the middle controls. Eden's native slots and Matrix's orb stay still.
            int top=screen instanceof BayScreen && !screen.compact()?screen.B-1:screen.I-3;
            if(!themeChange){
                current.region(0,0,W,top,0,1,h);
                current.region(0,screen.I-3,181,h-25,0,1,h);
                current.region(0,h-25,W,h,0,1,h);
                // Keep the outer strokes stationary even during a slide.
                current.region(306,top,W,h-25,0,1,h);
                current.region(0,top,10,screen.I-3,0,1,h);
            }
            for(int i=count-1;i>=0;i--){
                Sheet layer=layers[i];layer.texture.bind();
                if(themeChange)layer.region(0,0,W,h,0,layer.alpha,h);
                else {
                    layer.region(10,top,306,screen.I-3,layer.x,layer.alpha,h);
                    layer.region(181,screen.I-3,306,h-25,layer.x,layer.alpha,h);
                }
            }
        }
        art.emblem(screen,now);
    }
}
