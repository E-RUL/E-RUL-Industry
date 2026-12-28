package com.erul.industry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.gui.FontRenderer;
import static org.lwjgl.opengl.GL11.*;
import static java.lang.Math.*;

/** World-local, client-only feedback for the player who ran the check. */
final class FaultOverlay {
    private static int[] positions;
    private static long until;
    private static java.lang.ref.WeakReference<net.minecraft.world.World> world;
    static void show(FaultList list){
        world=new java.lang.ref.WeakReference<>(Minecraft.func_71410_x().field_71441_e);
        positions=list.data[0]==0?null:list.data.clone();
        until=System.nanoTime()+90000000000L;
    }
    static void render(){
        if(positions==null)return;
        Minecraft mc=Minecraft.func_71410_x();
        if(System.nanoTime()>until || mc.field_71441_e!=world.get()){positions=null;return;}
        glPushAttrib(GL_ENABLE_BIT|GL_COLOR_BUFFER_BIT|GL_CURRENT_BIT|GL_DEPTH_BUFFER_BIT|GL_LINE_BIT|GL_TEXTURE_BIT);
        try{
            glDisable(GL_LIGHTING);glDisable(GL_DEPTH_TEST);glDisable(GL_FOG);glDisable(GL_ALPHA_TEST);
            glDepthMask(false);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);
            for(int i=0;i<24 && positions[i]!=0;i+=4){
                double x=positions[i+1]+.5-RenderManager.field_78725_b;
                double y=positions[i+2]+.5-RenderManager.field_78726_c;
                double z=positions[i+3]+.5-RenderManager.field_78723_d;
                double dist=sqrt(x*x+y*y+z*z);
                int kind=positions[i],color=kind==4?0xb995ff:kind==2?0xffbb23:kind==3?0x52ceff:0xff353b;
                glPushMatrix();
                try{
                    glTranslated(x,y,z);
                    glDisable(GL_TEXTURE_2D);
                    for(int pass=0;pass<2;pass++){
                        glLineWidth(pass==0?5:2.5f);
                        if(pass==0)glColor4d(.13,.03,.02,.85);
                        else glColor4d((color>>16)/255.,(color>>8&255)/255.,(color&255)/255.,.89+.11*sin(System.nanoTime()*5e-9));
                        glBegin(GL_LINES);
                        for(double a:new double[]{-.51,.51})for(double b:new double[]{-.51,.51}){
                            glVertex3d(-.51,a,b);glVertex3d(.51,a,b);
                            glVertex3d(a,-.51,b);glVertex3d(a,.51,b);
                            glVertex3d(a,b,-.51);glVertex3d(a,b,.51);
                        }
                        glEnd();
                    }
                    glEnable(GL_TEXTURE_2D);
                    glRotated(-RenderManager.field_78727_a.field_78735_i,0,1,0);
                    glRotated(RenderManager.field_78727_a.field_78732_j,1,0,0);
                    double scale=max(.026,dist*.00295);
                    glTranslated(0,.7+scale*12,0);glScaled(-scale,-scale,scale);
                    String label=(kind==4?"◆ ":"#")+(1+i/4)+" "+round(dist)+"m";
                    FontRenderer font=mc.field_71466_p;
                    int left=-font.func_78256_a(label)/2;
                    glDisable(GL_TEXTURE_2D);glDisable(GL_CULL_FACE);
                    glColor4d(.07,.025,.02,.87);glBegin(GL_QUADS);
                    glVertex3d(left-3,-2,0);glVertex3d(-left+3,-2,0);
                    glVertex3d(-left+3,11,0);glVertex3d(left-3,11,0);glEnd();
                    glEnable(GL_TEXTURE_2D);font.func_78261_a(label,left,0,0xffffedcd);
                }finally{glPopMatrix();}
            }
        }finally{glPopAttrib();}
    }
}
