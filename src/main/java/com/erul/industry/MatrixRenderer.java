package com.erul.industry;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.WeakHashMap;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;
import static java.lang.Math.*;

/** Concentric in-world geometry, anchored one radius behind the controller. */
public final class MatrixRenderer {
    private static final WeakHashMap<MatrixTile,Boolean> loaded=new WeakHashMap<>();
    static void track(MatrixTile tile){loaded.put(tile,Boolean.TRUE);}
    @SubscribeEvent public void render(RenderWorldLastEvent event){
        for(MatrixTile machine:loaded.keySet()){
            IGregTechTileEntity base=machine.getBaseMetaTileEntity();
            if(base==null || !machine.isValid() || !base.isActive()
                || base.getWorld()!=net.minecraft.client.Minecraft.func_71410_x().field_71441_e)continue;
            double x=base.getXCoord()-RenderManager.field_78725_b;
            double y=base.getYCoord()-RenderManager.field_78726_c;
            double z=base.getZCoord()-RenderManager.field_78723_d;
            if(x*x+y*y+z*z<128*128)draw(base,x,y,z,event.partialTicks);
        }
    }
    private void draw(IGregTechTileEntity t,double x,double y,double z,float partial){
        ForgeDirection f=t.getFrontFacing();
        double time=t.getWorld().func_82737_E()%360000+partial;
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT|GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();
        try{
            GL11.glTranslated(x+.5-MatrixLayout.RADIUS*f.offsetX,y,z+.5-MatrixLayout.RADIUS*f.offsetZ);
            GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glDisable(GL11.GL_LIGHTING);GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            EdenRenderer.ritual(time,true,false,false,1);
        }finally{GL11.glPopMatrix();GL11.glPopAttrib();}
    }
}
