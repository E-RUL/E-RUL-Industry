package com.erul.industry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Let the active resource pack supply the original port and casing. No shared block or
 * upstream sprite is modified. Rendering uses only a position lookup and the panel mask. */
@SideOnly(Side.CLIENT)
public final class OutputSkin extends TextureAtlasSprite {
    private static final IIcon[] faces = new IIcon[256];
    private static final Map<Long,OutputPanel> active = new ConcurrentHashMap<>();
    static final ConcurrentLinkedQueue<OutputPanel> queue = new ConcurrentLinkedQueue<>();
    private static int ticks;
    private static World last;
    private final int mask;
    private static final IIcon[] astral = new IIcon[256];
    private final boolean shrine;
    private OutputSkin(String name,int mask,boolean shrine) {
        super(name); this.mask=mask; this.shrine=shrine;
    }
    private static long key(int x,int y,int z) { return ((long)x<<34) ^ (((long)z & 0x3ffffffL)<<8) ^ (y&255); }
    static boolean connected(int x,int y,int z) { return active.containsKey(key(x,y,z)); }
    static void tick() {
        World w=Minecraft.func_71410_x().field_71441_e;
        if (last!=w) { active.clear(); last=w; }
        if (w==null) { queue.clear(); return; }
        ticks++;
        OutputPanel p;
        while ((p=queue.poll())!=null) {
            if (p.dim!=w.field_73011_w.field_76574_g) continue;
            long k=key(p.x,p.y,p.z);
            p.expiry=ticks+110;
            if (p.attached ? active.put(k,p)==null : active.remove(k)!=null) invalidate(w,p);
        }
        if (ticks%10==0) for (OutputPanel a:active.values())
            if (ticks-a.expiry>=0 && active.remove(key(a.x,a.y,a.z),a)) invalidate(w,a);
    }
    private static void invalidate(World w,OutputPanel p) {
        w.func_147458_c(p.x-1,p.y-1,p.z-1,p.x+1,p.y+1,p.z+1);
    }
    public static IIcon face(IBlockAccess w,int x,int y,int z,int side) {
        if (!connected(x,y,z)) return null;
        if (FactoryBlocks.backing(w,x,y,z)==FactoryBlocks.Part.SACRISTY)
            return astral[FactoryBlocks.Part.SACRISTY.mask(w,x,y,z,side)];
        return faces[SubspaceBlocks.mask(SubspaceBlocks.Part.CASING,w,x,y,z,side)];
    }
    static void stitch(TextureMap atlas) {
        java.util.Arrays.fill(faces,null);
        java.util.Arrays.fill(astral,null);
        if (!cpw.mods.fml.common.Loader.isModLoaded("MessTech")) return;
        try {
            java.lang.reflect.Method add=TextureMap.class.getMethod("setTextureEntry",String.class,TextureAtlasSprite.class);
            for (int i=0;i<256;i++) if (SubspaceBlocks.validPanel(i)) {
                String name=Industry.ID+":connected_essentia_"+i;
                OutputSkin s=new OutputSkin(name,i,false);
                if (Boolean.TRUE.equals(add.invoke(atlas,name,s))) faces[i]=s;
                name=Industry.ID+":astral_essentia_"+i;
                s=new OutputSkin(name,i,true);
                if (Boolean.TRUE.equals(add.invoke(atlas,name,s))) astral[i]=s;
            }
        } catch (ReflectiveOperationException ex) {
            org.apache.logging.log4j.LogManager.getLogger("ERUL-Industry").warn("Essentia atlas unavailable",ex);
        }
    }
    public boolean hasCustomLoader(IResourceManager r,ResourceLocation path) { return true; }
    private static BufferedImage read(IResourceManager r,String name) throws java.io.IOException {
        try (InputStream in=r.func_110536_a(new ResourceLocation(name)).func_110527_b()) { return ImageIO.read(in); }
    }
    public boolean load(IResourceManager r,ResourceLocation path) {
        try {
            String base=shrine?"factory/sacristy":"subspace/subspace_casing";
            BufferedImage casing=read(r,Industry.ID+":textures/blocks/"+base+(mask==0?"":"_"+mask)+".png");
            BufferedImage face=read(r,"messtech:textures/blocks/essentiaHatch.png");
            int n=casing.getWidth(), edge=Math.max(1,n/4);
            BufferedImage out=new BufferedImage(n,n,BufferedImage.TYPE_INT_ARGB);
            for(int y=0;y<n;y++)for(int x=0;x<n;x++){
                int color=casing.getRGB(x,y);
                if(x>=edge && y>=edge && x<n-edge && y<n-edge) {
                    int center=face.getRGB(x*face.getWidth()/n,y*face.getWidth()/n);
                    if ((center>>>24)!=0) color=center;
                }
                out.setRGB(x,y,color);
            }
            BufferedImage[] levels=new BufferedImage[1+Integer.numberOfTrailingZeros(n)];
            levels[0]=out;
            func_147964_a(levels,null,false);
            return false;
        } catch (Exception failure) {
            (shrine?astral:faces)[mask]=null;
            if (mask==0) org.apache.logging.log4j.LogManager.getLogger("ERUL-Industry").warn("Essentia port unavailable",failure);
            return true;
        }
    }
}
