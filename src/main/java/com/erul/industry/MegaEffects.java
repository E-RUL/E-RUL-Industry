package com.erul.industry;

import com.erul.industry.MegaLayout.Kind;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.culling.Frustrum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;

/** All emitters belong to a live client MTE. No free particles, entities, or saved animation state. */
@SideOnly(Side.CLIENT)
public final class MegaEffects extends MegaContours {
    private static final Map<MegaIndustry, View> active = new IdentityHashMap<>();
    private static final ResourceLocation FILAMENT =
        new ResourceLocation(Industry.ID, "textures/effects/mega_filament.png");
    private static final ResourceLocation[] CIRCLES = {
        seal("blood"), seal("thaum"), seal("botany"), seal("witch"), seal("transit")
    };
    private static ResourceLocation seal(String key) {
        return new ResourceLocation(Industry.ID,"textures/effects/ritual/"+key+".png");
    }
    private final Tessellator batch = Tessellator.field_78398_a;

    static void register() {
        MegaEffects renderer = new MegaEffects();
        MinecraftForge.EVENT_BUS.register(renderer);
        FMLCommonHandler.instance().bus().register(renderer);
    }

    // The new observatory has a separate formed bit. Never resurrect the
    // observatory from an old work byte after losing its structure.
    private static int generation(MegaIndustry machine) {
        int g=machine.effectGeneration();
        if(machine.kind!=Kind.MAGIC) return g;
        return machine.magicFormed() ? 28 : g==28 ? 0 : g;
    }

    static void track(MegaIndustry machine) {
        int gen = generation(machine);
        if (gen != 28 && gen != 27 && gen != 26) return;
        IGregTechTileEntity base = machine.getBaseMetaTileEntity();
        ExtendedFacing axes = machine.getExtendedFacing();
        if (base == null || axes == null || axes.getDirection().offsetY != 0
                || axes.getDirection() != base.getFrontFacing()) return;
        View v = active.get(machine);
        if (v == null || v.gen != gen || v.axes != axes || v.base != base) {
            v = new View(machine.kind,base,axes,gen);
            active.put(machine,v);
        }
        v.seen = true;
    }

    private static final class View {
        final IGregTechTileEntity base;
        final ExtendedFacing axes;
        final int gen;
        final double ox, oy, oz, mx, my, mz, rx, ry, rz;
        final int xx, xz, zx, zz;
        final ArcaneCircles circles;
        boolean seen, complete, showCircles;
        int detail;
        double intensity, minWidth;
        View(Kind kind, IGregTechTileEntity base, ExtendedFacing axes, int gen) {
            this.base=base; this.axes=axes; this.gen=gen;
            int[] a = new int[3], b = new int[3], c = new int[3];
            axes.getWorldOffset(new int[]{1,0,0},a);
            axes.getWorldOffset(new int[]{0,-1,0},b);
            axes.getWorldOffset(new int[]{0,0,-1},c);
            xx=a[0]; xz=a[2]; zx=c[0]; zz=c[2];
            int front = gen==28 ? kind.frontZ : kind.oldDepth/2;
            ox=base.getXCoord()+.5-front*zx;
            oy=base.getYCoord()+.5-2*b[1];
            oz=base.getZCoord()+.5-front*zz;
            circles=kind==Kind.MAGIC && gen==28 ? new ArcaneCircles() : null;
            double halfZ=(kind.depth(gen)-1)/2., halfY=(circles==null ? kind.top(gen)+2 : ArcaneCircles.TOP)/2.;
            mx=ox+(front-halfZ)*zx; my=oy+halfY; mz=oz+(front-halfZ)*zz;
            rx=abs(xx)*kind.half(gen)+abs(zx)*halfZ+.5;
            rz=abs(xz)*kind.half(gen)+abs(zz)*halfZ+.5;
            ry=halfY+.5;
        }

        boolean valid(MegaIndustry machine, World world) {
            if (world == null || base.getWorld()!=world || generation(machine)!=gen
                    || machine.getBaseMetaTileEntity()!=base || base.getMetaTileEntity()!=machine
                    || !machine.isValid() || machine.getExtendedFacing()!=axes
                    || axes.getDirection()!=base.getFrontFacing()) return false;
            int x=base.getXCoord(), y=base.getYCoord(), z=base.getZCoord();
            return !world.func_72964_e(x>>4,z>>4).func_76621_g() && world.func_147438_o(x,y,z)==base;
        }

        // Never query a tile in an unloaded chunk. Hold effects until the whole
        // volume is present so no exposed tail hangs in empty streaming terrain.
        boolean loaded(World world) {
            int x0=(int)floor(mx-rx)>>4, z0=(int)floor(mz-rz)>>4;
            int x1=(int)floor(mx+rx-1)>>4, z1=(int)floor(mz+rz-1)>>4;
            for (int x=x0;x<=x1;x++) for (int z=z0;z<=z1;z++)
                // In 1.7.10 ChunkProviderClient.chunkExists always returns true.
                // A missing client chunk yields the provider's empty sentinel instead.
                if (world.func_72964_e(x,z).func_76621_g()) return false;
            return true;
        }
    }

    @SubscribeEvent public void end(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || active.isEmpty()) return;
        Minecraft mc=Minecraft.func_71410_x();
        if (mc.func_147113_T()) return;
        World world=mc.field_71441_e;
        Iterator<Map.Entry<MegaIndustry,View>> it=active.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<MegaIndustry,View> e=it.next();
            View v=e.getValue();
            if (!v.seen || !v.valid(e.getKey(),world)) { it.remove(); continue; }
            v.seen=false;
            if (v.circles!=null) v.circles.advance(e.getKey().magicProcesses());
            v.complete=mc.field_71474_y.field_74362_aa<2 && v.loaded(world);
        }
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event) {
        if (event.world.field_72995_K) active.clear();
    }

    @SubscribeEvent public void chunk(ChunkEvent.Unload event) {
        if (!event.world.field_72995_K || active.isEmpty()) return;
        int x=event.getChunk().field_76635_g<<4, z=event.getChunk().field_76647_h<<4;
        for (View v : active.values())
            if (x<v.mx+v.rx && x+16>v.mx-v.rx && z<v.mz+v.rz && z+16>v.mz-v.rz) v.complete=false;
    }

    private View view;
    private double dx, dy, dz, eyeX, eyeY, eyeZ, gain, minimum;

    @SubscribeEvent public void render(RenderWorldLastEvent event) {
        if (active.isEmpty()) return;
        Minecraft mc=Minecraft.func_71410_x();
        World world=mc.field_71441_e;
        int setting=mc.field_71474_y.field_74362_aa;
        if (setting>=2 || world==null) return;
        double x=RenderManager.field_78725_b, y=RenderManager.field_78726_c, z=RenderManager.field_78723_d;
        Frustrum clip=new Frustrum();
        clip.func_78547_a(x,y,z);
        boolean pushed=false, drawing=false, anyCircles=false;
        try {
            for (Map.Entry<MegaIndustry,View> e : active.entrySet()) {
                View v=e.getValue();
                MegaIndustry machine=e.getKey();
                v.showCircles=false;
                if (!v.complete || !v.valid(machine,world)) continue;
                double u=max(0,abs(x-v.mx)-v.rx), h=max(0,abs(y-v.my)-v.ry), w=max(0,abs(z-v.mz)-v.rz);
                double distance=sqrt(u*u+h*h+w*w);
                if (distance>=152 || !clip.func_78548_b(v.mx-v.rx-2,v.my-v.ry-2,v.mz-v.rz-2,
                        v.mx+v.rx+2,v.my+v.ry+2,v.mz+v.rz+2)) continue;
                if (!pushed) {
                    glPushAttrib(GL_ALL_ATTRIB_BITS);
                    glPushClientAttrib(GL_CLIENT_VERTEX_ARRAY_BIT);
                    pushed=true;
                    glEnable(GL_TEXTURE_2D); glDisable(GL_CULL_FACE); glDisable(GL_ALPHA_TEST);
                    glDisable(GL_LIGHTING); glDisable(GL_FOG);
                    glEnable(GL_DEPTH_TEST); glDepthMask(false);
                    glEnable(GL_BLEND); glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
                    mc.func_110434_K().func_110577_a(FILAMENT);
                    batch.func_78382_b();
                    drawing=true;
                }
                view=v;
                dx=v.ox-x; dy=v.oy-y; dz=v.oz-z;
                eyeX=-dx*v.xx-dz*v.xz; eyeY=-dy; eyeZ=-dx*v.zx-dz*v.zz;
                int quality = distance>84 ? 0 : distance>32 ? 1 : 2;
                if (setting==1 || active.size()>5) quality=max(0,quality-1);
                minimum=.08+.0036*distance;
                gain=min(1,(152-distance)/32)*(setting==1 ? .78 : 1);
                daylight = machine.kind==Kind.NIGHT && v.gen==28 && !world.field_73011_w.field_76576_e
                    ? min(1,max(0,(world.func_72971_b(event.partialTicks)-.24)/.74)) : 0;
                double time=world.func_82737_E()+(double)event.partialTicks;
                if (v.circles==null) {
                    draw(machine.kind,v.gen,time,quality);
                    continue;
                }
                int mask=machine.magicProcesses();
                if (mask!=0) draw(Kind.MAGIC,28,time,quality);
                anyCircles=v.showCircles=true;
                v.intensity=gain;
                v.detail=quality;
                v.minWidth=minimum;
            }
            if (anyCircles) {
                drawing=false;
                batch.func_78381_a();
                double time=world.func_82737_E()+(double)event.partialTicks;
                for (Map.Entry<MegaIndustry,View> e : active.entrySet()) {
                    View v=e.getValue();
                    if (!v.showCircles) continue;
                    view=v;
                    dx=v.ox-x; dy=v.oy-y; dz=v.oz-z;
                    drawCircles(mc,e.getKey().magicProcesses(),time,event.partialTicks);
                }
                // Apply the small process highlights last so the painted bezel
                // never hides them. Real blocks still mask both passes.
                mc.func_110434_K().func_110577_a(FILAMENT);
                batch.func_78382_b();
                drawing=true;
                daylight=0;
                for (Map.Entry<MegaIndustry,View> e : active.entrySet()) {
                    View v=e.getValue();
                    if (!v.showCircles) continue;
                    view=v;
                    dx=v.ox-x; dy=v.oy-y; dz=v.oz-z;
                    eyeX=-dx*v.xx-dz*v.xz; eyeY=-dy; eyeZ=-dx*v.zx-dz*v.zz;
                    gain=v.intensity; minimum=v.minWidth;
                    v.circles.accents(this,e.getKey().magicProcesses(),time,event.partialTicks,v.detail);
                }
            }
        } finally {
            view=null;
            try { if (drawing) batch.func_78381_a(); }
            finally { if (pushed) { glPopClientAttrib(); glPopAttrib(); } }
        }
    }

    // Configure only this standalone texture. Texture reloads reset the
    // filter, so they regenerate the mip chain on the next visible draw.
    private static void bindSeal(Minecraft mc,int id) {
        mc.func_110434_K().func_110577_a(CIRCLES[id]);
        if (glGetTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER)==GL_LINEAR_MIPMAP_LINEAR) return;
        org.lwjgl.opengl.ContextCapabilities caps=org.lwjgl.opengl.GLContext.getCapabilities();
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        if (caps.OpenGL30 || caps.GL_EXT_framebuffer_object) {
            glTexParameteri(GL_TEXTURE_2D,org.lwjgl.opengl.GL12.GL_TEXTURE_MAX_LEVEL,7);
            if (caps.OpenGL30) org.lwjgl.opengl.GL30.glGenerateMipmap(GL_TEXTURE_2D);
            else org.lwjgl.opengl.EXTFramebufferObject.glGenerateMipmapEXT(GL_TEXTURE_2D);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
            if (caps.GL_EXT_texture_filter_anisotropic) {
                glTexParameterf(GL_TEXTURE_2D,org.lwjgl.opengl.EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT,
                    min(16f,glGetFloat(org.lwjgl.opengl.EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT)));
                glTexParameterf(GL_TEXTURE_2D,org.lwjgl.opengl.GL14.GL_TEXTURE_LOD_BIAS,-.5f);
            }
        } else glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
    }

    private void drawCircles(Minecraft mc,int mask,double time,double partial) {
        ArcaneCircles c=view.circles;
        // Back-to-front within each stack. A plane above the eye and a plane
        // below it cannot overlap along the same view ray.
        int below=0;
        while(below<4 && ArcaneCircles.height(below,time)<-dy) below++;
        for (int n=0;n<4;n++) {
            int i=n<below ? n : 3-(n-below);
            boolean on=ArcaneCircles.hot(mask,i);
            double a=c.angle(i,mask,partial), r=c.radius(i,mask,partial);
            double y=ArcaneCircles.height(i,time);
            // Full vertex alpha throughout. Only the PNG's open areas,
            // antialiasing and soft fringe allow the background through.
            // Do not multiply the solid strokes by particle or distance fades.
            bindSeal(mc,i);
            batch.func_78382_b();
            try {
                batch.func_78384_a(on?0xffffff:0xababab,255);
                band(y,r,a,32,298);
                band(y,r,-.64*a,298,382);
            } finally { batch.func_78381_a(); }
            if (view.detail>0) {
                bindSeal(mc,4);
                batch.func_78382_b();
                try {
                    batch.func_78384_a(on?0xffffff:0x828282,255);
                    band(y,r,1.6*a,280,316);
                } finally { batch.func_78381_a(); }
            }
        }
    }

    // Two annuli. Leave the central opening empty. Each 4K texture has its own mip chain. The split passes through
    // an unpainted moat and all 32 outer chords clear the tips at radius 376.
    private static final int SECTORS=32;
    private static final double[] X=new double[SECTORS+1], Z=new double[SECTORS+1];
    static {
        for(int i=0;i<=SECTORS;i++){
            X[i]=cos(2*PI*i/SECTORS);
            Z[i]=sin(2*PI*i/SECTORS);
        }
    }
    private void band(double y,double r,double angle,double lo,double hi) {
        double cu=.5, cv=.5;
        double ca=cos(angle)*r/384, sa=sin(angle)*r/384;
        double a=ca,b=sa;
        for (int k=1;k<=SECTORS;k++) {
            double u=ca*X[k]-sa*Z[k], v=sa*X[k]+ca*Z[k];
            vertex(a*lo,y,b*lo,cu+lo*X[k-1]/768,cv+lo*Z[k-1]/768);
            vertex(a*hi,y,b*hi,cu+hi*X[k-1]/768,cv+hi*Z[k-1]/768);
            vertex(u*hi,y,v*hi,cu+hi*X[k]/768,cv+hi*Z[k]/768);
            vertex(u*lo,y,v*lo,cu+lo*X[k]/768,cv+lo*Z[k]/768);
            a=u; b=v;
        }
    }

    private void tint(int rgb, double alpha) {
        // One premultiplied batch. Zero coverage gives pure additive light. The
        // warm daytime furnace filaments also cover a fraction of the blue sky,
        // so the orange crossing streams survive a bright background.
        int light=(int)(255*min(1,max(0,alpha*gain)));
        int coverage=daylight>0 && (rgb & 255)<200 ? (int)(light*.86*daylight) : 0;
        int r=((rgb>>16)*light+127)/255;
        int g=(((rgb>>8)&255)*light+127)/255;
        int b=((rgb&255)*light+127)/255;
        batch.func_78384_a((r<<16)|(g<<8)|b,coverage);
    }

    private void vertex(double x,double y,double z,double u,double v) {
        batch.func_78374_a(dx+x*view.xx+z*view.zx,dy+y,dz+x*view.xz+z*view.zz,u,v);
    }

    // Camera-facing quad, still entirely in world space. A nearly axial beam has no
    // projected tangent, so use a single glint instead of normalising a zero vector.
    @Override void stroke(double x,double y,double z,double u,double v,double w,
                          double width,int rgb,double from,double to) {
        double ax=u-x, ay=v-y, az=w-z;
        double bx=eyeX-x, by=eyeY-y, bz=eyeZ-z;
        double nx=ay*bz-az*by, ny=az*bx-ax*bz, nz=ax*by-ay*bx;
        double n=nx*nx+ny*ny+nz*nz;
        if (n<1e-10) {
            if (ax*ax+ay*ay+az*az>.01) flare(x,y,z,width,rgb,.5*max(from,to));
            return;
        }
        double f=max(width,minimum)/sqrt(n);
        nx*=f; ny*=f; nz*=f;
        tint(rgb,from);
        vertex(x-nx,y-ny,z-nz,0,.5); vertex(x+nx,y+ny,z+nz,1,.5);
        tint(rgb,to);
        vertex(u+nx,v+ny,w+nz,1,.5); vertex(u-nx,v-ny,w-nz,0,.5);
    }

    @Override void flare(double x,double y,double z,double radius,int rgb,double light) {
        double a=eyeX-x,b=eyeY-y,c=eyeZ-z, h=sqrt(a*a+c*c), distance=sqrt(h*h+b*b);
        if (distance<.15) return;
        double ux=h<1e-6 ? radius : radius*c/h, uz=h<1e-6 ? 0 : -radius*a/h;
        double vx=b*uz/distance, vy=radius*h/distance, vz=-b*ux/distance;
        tint(rgb,light*min(1,distance/radius));
        vertex(x-ux-vx,y-vy,z-uz-vz,0,0); vertex(x+ux-vx,y-vy,z+uz-vz,1,0);
        vertex(x+ux+vx,y+vy,z+uz+vz,1,1); vertex(x-ux+vx,y+vy,z-uz+vz,0,1);
    }
}
