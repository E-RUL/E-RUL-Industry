package com.erul.industry;

import java.util.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/** Per-dimension inventory. Coordinates are chunk indices. Call from the server thread. */
public final class FreeYazi extends WorldSavedData {
    static final int INTERVAL=40, BUDGET=128, THRESHOLD=5000, DECAY_STEPS=12000/INTERVAL;
    static final int RANGE = 12, POINTS_PER_COMB = 2_000, POINTS_PER_BUNDLE = 8, STORAGE_PER_COMB = 131_072;
    private static final int[] DX={1,-1,0,0}, DZ={0,0,1,-1};
    private static final class Cell {
        long points;
        int decaySteps,phase;
        Cell(long position){phase=Long.hashCode(position)&31;}
    }
    private final Map<Long,Cell> stock=new HashMap<>();
    private final LinkedHashSet<Long> queue=new LinkedHashSet<>();
    // Persist the receipt with the balance. Extraction and diffusion must never reopen it.
    private final Set<String> released=new HashSet<>();
    public FreeYazi(String name){super(name);}
    public static FreeYazi get(World w){
        if(w.field_72995_K)throw new IllegalArgumentException("Server world required");
        String key="erul_yazi_"+w.field_73011_w.field_76574_g;
        FreeYazi store=(FreeYazi)w.func_72943_a(FreeYazi.class,key);
        if(store==null){store=new FreeYazi(key);w.func_72823_a(key,store);}
        return store;
    }
    private static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    public long amount(int x,int z){
        Cell cell=stock.get(key(x,z));
        return cell==null?0:cell.points;
    }

    static int rate(int groups) {
        return groups * POINTS_PER_COMB / POINTS_PER_BUNDLE * groups;
    }

    // Opposite corners of the plate array, in world blocks. Visit the footprint first, then each outer ring.
    static int[] captureBand(int[] a, int[] end) {
        int left = Math.min(a[0], end[0]) >> 4, right = Math.max(a[0], end[0]) >> 4;
        int top = Math.min(a[2], end[2]) >> 4, bottom = Math.max(a[2], end[2]) >> 4;
        int width = right - left + 1 + 2 * RANGE, depth = bottom - top + 1 + 2 * RANGE;
        int[] cells = new int[width * depth * 2];
        int cursor = 0;
        for (int ring = 0; ring <= RANGE; ring++) {
            for (int x = left - ring; x <= right + ring; x++) {
                int step = ring == 0 || x == left - ring || x == right + ring ? 1 : bottom - top + 2 * ring;
                for (int z = top - ring; z <= bottom + ring; z += step) {
                    cells[cursor++] = x;
                    cells[cursor++] = z;
                }
            }
        }
        return cells;
    }

    long inRange(int[] cells, long limit) {
        long points = 0;
        for (int i = 0; i < cells.length && points < limit; i += 2) {
            points += Math.min(limit - points, amount(cells[i], cells[i + 1]));
        }
        return points;
    }

    // A bundle may straddle chunks. Quote and debit together on the server thread, never rounding up.
    int capture(int[] cells, int groups, int room) {
        if (groups <= 0 || room < groups) return 0;
        int limit = Math.min(rate(groups), room) / groups * POINTS_PER_BUNDLE;
        int bundles = (int)inRange(cells, limit) / POINTS_PER_BUNDLE;
        int remaining = bundles * POINTS_PER_BUNDLE;
        for (int i = 0; i < cells.length && remaining > 0; i += 2) {
            remaining -= (int)extract(cells[i], cells[i + 1], remaining);
        }
        return bundles * groups;
    }

    boolean released(String id){return released.contains(id);}
    void release(Erosion blast){
        if(!released.add(blast.id))return;
        fallout(blast.x,blast.z,blast.radius,blast.release);
        func_76185_a();
    }
    // Distance to the nearest block centre: the same horizontal footprint as Erosion, even at chunk edges.
    void fallout(int x,int z,int radius,long total) {
        int left=(x-radius)>>4, top=(z-radius)>>4;
        int width=1+((x+radius)>>4)-left, depth=1+((z+radius)>>4)-top;
        double[] weights=new double[width*depth];
        double sum=0;
        for (int i=0;i<weights.length;i++) {
            int dx=x-((left+i%width)<<4), dz=z-((top+i/width)<<4);
            int u=Math.max(0,Math.max(-dx,dx-15)), v=Math.max(0,Math.max(-dz,dz-15));
            if (u*u+v*v>radius*radius) continue;
            double slope=(radius+1-Math.hypot(u,v))/(radius+1);
            weights[i]=slope*slope;
            sum+=weights[i];
        }
        long spread=total-total/10, remaining=total;
        for (int i=0;i<weights.length;i++) {
            if (weights[i]==0) continue;
            long share=Math.max(1,(long)(spread*weights[i]/sum));
            remaining-=inject(left+i%width,top+i/width,Math.min(remaining,share));
        }
        remaining-=inject(x>>4,z>>4,remaining);
        for (int i=0;remaining>0 && i<weights.length;i++) {
            if (weights[i]>0) remaining-=inject(left+i%width,top+i/width,remaining);
        }
    }
    void plume(int cx,int cz,long points){
        long unit=points/16;
        // Separable 1:2:1 plume. Keep the rounding remainder in the central cell.
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            long share=(2-Math.abs(dx))*(2-Math.abs(dz))*unit;
            if(dx==0 && dz==0)share+=points%16;
            inject(cx+dx,cz+dz,share);
        }
    }
    // Both reads and withdrawals stop at the requested limit, even for saturated cells.
    int nearby(int cx,int cz,int limit,boolean withdraw){
        int remaining=limit;
        for(int i=0;i<9 && remaining>0;i++){
            int cell=(i+4)%9; // use the local chunk first
            int x=cx+cell%3-1,z=cz+cell/3-1;
            long n=withdraw?extract(x,z,remaining):Math.min(remaining,amount(x,z));
            remaining-=(int)n;
        }
        return limit-remaining;
    }
    /** Return the amount actually accepted. A saturated chunk cannot wrap around. */
    public long inject(int x,int z,long points){
        if(points<=0)return 0;
        long id=key(x,z);
        Cell cell=stock.get(id);
        if(cell==null){
            cell=new Cell(id);
            stock.put(id,cell);
            queue.add(id);
        }
        long added=Math.min(Long.MAX_VALUE-cell.points,points);
        cell.points+=added;
        if(added>0)func_76185_a();
        return added;
    }
    public long extract(int x,int z,long points){
        if(points<=0)return 0;
        long id=key(x,z);
        Cell cell=stock.get(id);
        if(cell==null)return 0;
        long taken=Math.min(cell.points,points);
        cell.points-=taken;
        if(cell.points==0){stock.remove(id);queue.remove(id);}
        func_76185_a();
        return taken;
    }
    static long decay(long n){return n>0 && n<THRESHOLD?1:0;}
    void update(World w,long tick){
        if(tick%INTERVAL!=0 || queue.isEmpty())return;
        int budget=Math.min(BUDGET,queue.size());
        long[] work=new long[budget];
        Iterator<Long> it=queue.iterator();
        for(int i=0;i<budget;i++){work[i]=it.next();it.remove();}
        for(long id:work){
            int x=(int)(id>>32),z=(int)id;
            Cell cell=stock.get(id);
            queue.add(id);
            if(!w.func_72899_e(x<<4,64,z<<4))continue;
            // Count each loaded cell's turns, independently of queue length and restarts.
            cell.phase=(cell.phase+1)&31;
            func_76185_a();
            if(decay(cell.points)>0 && ++cell.decaySteps>=DECAY_STEPS){
                cell.decaySteps=0;
                extract(x,z,1);
            }
            long base=cell.points;
            for(int side=0;side<4;side++){
                int a=x+DX[side],b=z+DZ[side];
                if(!w.func_72899_e(a<<4,64,b<<4))continue;
                long difference=base-amount(a,b);
                if(difference<2)continue;
                long transfer=difference/32;
                // A sub-unit gradient can move one point, rotating the four destinations.
                if(transfer==0 && cell.phase==side*8)transfer=1;
                if(transfer>0)inject(a,b,extract(x,z,transfer));
            }
        }
    }
    @Override public void func_76184_a(NBTTagCompound n){
        stock.clear();queue.clear();
        released.clear();
        NBTTagList receipts=n.func_150295_c("released",8);
        for(int i=0;i<receipts.func_74745_c();i++)released.add(receipts.func_150307_f(i));
        NBTTagList list=n.func_150295_c("chunks",10);
        for(int i=0;i<list.func_74745_c();i++){
            NBTTagCompound row=list.func_150305_b(i);
            long id=row.func_74763_f("position"),value=row.func_74763_f("points");
            if(value<=0)continue;
            Cell cell=new Cell(id);
            cell.points=value;
            cell.decaySteps=Math.max(0,row.func_74762_e("decaySteps"))%DECAY_STEPS;
            cell.phase=row.func_74762_e("phase")&31;
            stock.put(id,cell);queue.add(id);
        }
    }
    @Override public void func_76187_b(NBTTagCompound n){
        NBTTagList receipts=new NBTTagList();
        for(String id:released)receipts.func_74742_a(new NBTTagString(id));
        n.func_74782_a("released",receipts);
        NBTTagList list=new NBTTagList();
        for(long id:queue){
            Cell cell=stock.get(id);
            NBTTagCompound row=new NBTTagCompound();
            row.func_74772_a("position",id);row.func_74772_a("points",cell.points);
            row.func_74768_a("decaySteps",cell.decaySteps);row.func_74768_a("phase",cell.phase);
            list.func_74742_a(row);
        }
        n.func_74782_a("chunks",list);
    }
}
