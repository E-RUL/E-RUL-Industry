package com.erul.industry;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.util.FakePlayer;

/** One irreversible, dimension-local decision. Only the outstanding chunk indices change. */
final class Erosion {
    static final int LOOKUPS=8;
    final String id;
    final int x,y,z,radius;
    final long release;
    final List<String> hits;
    private final int left,top,width,depth;
    private final ArrayDeque<Integer> pending=new ArrayDeque<>();

    private Erosion(String id,int x,int y,int z,int radius,long release,List<String> hits){
        this.id=id;
        this.x=x;
        this.y=y;
        this.z=z;
        this.radius=radius;
        this.release=release;
        this.hits=Collections.unmodifiableList(hits);
        left=(x-radius)>>4;
        top=(z-radius)>>4;
        width=((x+radius)>>4)-left+1;
        depth=((z+radius)>>4)-top+1;
    }
    static Erosion freeze(World world,RiftLedger.Rift r){
        int radius=RiftControl.radius(r.clock);
        List<String> hits=new ArrayList<>();
        for(Object o:world.field_73010_i){
            if(!(o instanceof EntityPlayerMP) || o instanceof FakePlayer)continue;
            EntityPlayerMP player=(EntityPlayerMP)o;
            if(player.field_70170_p==world && player.func_70089_S()
                    && player.func_70092_e(r.x+.5,r.y+.5,r.z+.5)<=radius*radius){
                hits.add(player.func_110124_au().toString());
            }
        }
        Erosion blast=new Erosion(r.id,r.x,r.y,r.z,radius,RiftControl.release(radius),hits);
        // At most 49 x 49 chunk bounds, no reads or loads of terrain at detonation.
        List<Integer> chunks=new ArrayList<>();
        for(int i=0;i<blast.width*blast.depth;i++){
            if(blast.distanceSquared(i)<=radius*radius)chunks.add(i);
        }
        chunks.sort(Comparator.comparingInt(blast::distanceSquared));
        // Open the centre first, then the columns beneath witnesses before the rest of the front.
        java.util.LinkedHashSet<Integer> urgent=new java.util.LinkedHashSet<>();
        urgent.add(((r.z>>4)-blast.top)*blast.width+(r.x>>4)-blast.left);
        for (Object o:world.field_73010_i) {
            if (!(o instanceof EntityPlayerMP)) continue;
            EntityPlayerMP p=(EntityPlayerMP)o;
            if (!hits.contains(p.func_110124_au().toString())) continue;
            int index=(((int)Math.floor(p.field_70161_v)>>4)-blast.top)*blast.width
                +((int)Math.floor(p.field_70165_t)>>4)-blast.left;
            if (chunks.contains(index)) urgent.add(index);
        }
        chunks.removeAll(urgent);
        blast.pending.addAll(urgent);
        blast.pending.addAll(chunks);
        return blast;
    }
    private int distanceSquared(int index){
        int dx=x-((left+index%width)<<4);
        int dz=z-((top+index/width)<<4);
        dx=Math.max(0,Math.max(-dx,dx-15));
        dz=Math.max(0,Math.max(-dz,dz-15));
        return dx*dx+dz*dz;
    }
    // Block centers and the rift have the same half-block offset. Include the exact surface.
    static int halfHeight(int radius,int dx,int dz){
        int square=radius*radius-dx*dx-dz*dz;
        return square<0?-1:(int)Math.sqrt(square);
    }
    boolean unfinished(){return !pending.isEmpty();}

    /** One loaded chunk (at most 65,536 positions) per step. */
    boolean step(WorldServer world){
        int attempts=Math.min(LOOKUPS,pending.size());
        for(int i=0;i<attempts;i++){
            int index=pending.getFirst();
            int cx=left+index%width,cz=top+index/width;
            if(world.func_72899_e(cx<<4,y,cz<<4)){
                clear(world,world.func_72964_e(cx,cz));
                pending.removeFirst();
                return true;
            }
            pending.addLast(pending.removeFirst());
        }
        return false;
    }
    private void clear(WorldServer world,Chunk chunk){
        // Detach live machines without calling breakBlock, inventory drops or neighbor cascades.
        for(Object value:chunk.field_150816_i.values().toArray()){
            TileEntity tile=(TileEntity)value;
            int dx=tile.field_145851_c-x,dy=tile.field_145848_d-y,dz=tile.field_145849_e-z;
            if(dx*dx+dy*dy+dz*dz<=radius*radius){
                world.func_147475_p(tile.field_145851_c,tile.field_145848_d,tile.field_145849_e);
            }
        }
        int mask=0;
        ExtendedBlockStorage[] sections=chunk.func_76587_i();
        for(int u=0;u<16;u++)for(int v=0;v<16;v++){
            int h=halfHeight(radius,(chunk.field_76635_g<<4)+u-x,(chunk.field_76647_h<<4)+v-z);
            if(h<0)continue;
            int low=Math.max(0,y-h),high=Math.min(255,y+h);
            for(int sy=low>>4;sy<=high>>4;sy++){
                ExtendedBlockStorage section=sections[sy];
                if(section==null || section.func_76663_a())continue;
                int bottom=Math.max(low,sy<<4),last=Math.min(high,(sy<<4)+15);
                for(int row=bottom;row<=last;row++){
                    int localY=row&15;
                    if(section.func_150819_a(u,localY,v)==Blocks.field_150350_a)continue;
                    section.func_150818_a(u,localY,v,Blocks.field_150350_a);
                    section.func_76654_b(u,localY,v,0);
                    section.func_76677_d(u,localY,v,0);
                    mask|=1<<sy;
                }
            }
            // Vanilla's skylight rebuild leaves the old height for completely empty columns.
            int height=chunk.field_76634_f[v<<4|u];
            if(height>low && height<=high+1)chunk.field_76634_f[v<<4|u]=0;
        }
        if(mask==0)return;
        chunk.func_76603_b();
        chunk.func_76630_e();
        // A partial S21 includes emptied sections. A full packet with an empty mask is an unload.
        S21PacketChunkData packet=null;
        for(Object o:world.field_73010_i){
            if(!(o instanceof EntityPlayerMP) || o instanceof FakePlayer)continue;
            EntityPlayerMP player=(EntityPlayerMP)o;
            if(!world.func_73040_p().func_72694_a(player,chunk.field_76635_g,chunk.field_76647_h))continue;
            if(packet==null)packet=new S21PacketChunkData(chunk,false,mask);
            player.field_71135_a.func_147359_a(packet);
        }
    }
    NBTTagCompound write(){
        NBTTagCompound n=new NBTTagCompound();
        n.func_74778_a("shot",id);
        n.func_74768_a("x",x);
        n.func_74768_a("y",y);
        n.func_74768_a("z",z);
        n.func_74768_a("radius",radius);
        n.func_74772_a("release",release);
        NBTTagList names=new NBTTagList();
        for(String hit:hits)names.func_74742_a(new NBTTagString(hit));
        n.func_74782_a("hits",names);
        int[] work=new int[pending.size()];
        int cursor=0;
        for(int index:pending)work[cursor++]=index;
        n.func_74783_a("remaining",work);
        return n;
    }
    static Erosion read(NBTTagCompound n){
        String id=n.func_74779_i("shot");
        int radius=n.func_74762_e("radius"),y=n.func_74762_e("y");
        long release=n.func_74763_f("release");
        if(id.isEmpty() || radius<64 || radius>RiftControl.MAX_RADIUS
                || y<0 || y>255 || release<=0)return null;
        List<String> hits=new ArrayList<>();
        NBTTagList names=n.func_150295_c("hits",8);
        for(int i=0;i<names.func_74745_c();i++)hits.add(names.func_150307_f(i));
        Erosion blast=new Erosion(id,n.func_74762_e("x"),y,n.func_74762_e("z"),radius,release,hits);
        boolean[] seen=new boolean[blast.width*blast.depth];
        for(int index:n.func_74759_k("remaining")){
            if(index<0 || index>=seen.length || seen[index] || blast.distanceSquared(index)>radius*radius)continue;
            seen[index]=true;
            blast.pending.addLast(index);
        }
        return blast;
    }
}
