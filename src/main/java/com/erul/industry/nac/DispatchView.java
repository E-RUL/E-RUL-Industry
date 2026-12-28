package com.erul.industry.nac;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.TextureFactory;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.util.ForgeDirection;

public final class DispatchView {
    static final Queue<DispatchState> inbox=new java.util.concurrent.ConcurrentLinkedQueue<>();
    private final Set<DispatchTile> panels=Collections.newSetFromMap(new IdentityHashMap<>());
    private final RoomRenderer renderer=new RoomRenderer();
    private static final ITexture[][] faces=new ITexture[12][];
    static ITexture[] textures(IGregTechTileEntity b,ForgeDirection side,ForgeDirection front){
        int s=side==front?3:side==front.getOpposite()?2:side.ordinal()<2?side.ordinal():4;
        boolean gold=b!=null && b.getWorld()!=null && NacGoldArea.contains(b.getWorld(),b.getXCoord(),b.getYCoord(),b.getZCoord());
        int index=s+(gold?6:0);
        if(faces[index]==null)faces[index]=new ITexture[]{TextureFactory.of(new gregtech.api.interfaces.IIconContainer(){
            public net.minecraft.util.IIcon getIcon(){
                net.minecraft.util.IIcon icon=NacModule.block.func_149691_a(s,3);
                return gold?NacGoldAtlas.goldIcon(icon):icon;
            }
            public net.minecraft.util.IIcon getOverlayIcon(){return null;}
            public net.minecraft.util.ResourceLocation getTextureFile(){return net.minecraft.client.renderer.texture.TextureMap.field_110575_b;}
        })};
        return faces[index];
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        World w=Minecraft.func_71410_x().field_71441_e;
        panels.removeIf(d->w==null || w!=d.func_145831_w() || !d.live());
        for(DispatchState m;(m=inbox.poll())!=null;){
            if(w==null || w.field_73011_w.field_76574_g!=m.dim || !w.func_72899_e(m.x,m.y,m.z))continue;
            DispatchTile d=DispatchMachine.resolve(w.func_147438_o(m.x,m.y,m.z));
            if(d==null||d.host==null)continue;
            panels.add(d);d.display=m.flags;NacGoldArea.sync(d,m.layout);
        }
    }
    @SubscribeEvent public void draw(RenderWorldLastEvent e){
        for(DispatchTile d:panels){
            double x=d.field_145851_c-RenderManager.field_78725_b,y=d.field_145848_d-RenderManager.field_78726_c,z=d.field_145849_e-RenderManager.field_78723_d;
            if(d.func_145831_w()==Minecraft.func_71410_x().field_71441_e && x*x+y*y+z*z<16384)
                renderer.func_147500_a(d,x,y,z,e.partialTicks);
        }
    }
}

