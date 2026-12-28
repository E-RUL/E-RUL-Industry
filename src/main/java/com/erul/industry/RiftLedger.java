package com.erul.industry;

import java.util.*;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSavedData;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import static com.erul.industry.PulseLayout.R;
import static com.erul.industry.RiftControl.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

/** Server-thread, per dimension. A committed shot owns its coordinates even without a controller. */
public final class RiftLedger extends WorldSavedData {
    public static final int RELEASE=PulseTiming.END, LIMIT=FULL, HEIGHT=2*HALF;
    public static final int UNKNOWN=0, ABSENT=1, INCOMPLETE=2, FORMED=3, UNPOWERED=4, ACTIVE=5, FAULT=6;
    static StabilizerTile pod(World w,int x,int y,int z){
        if(!w.func_72899_e(x,y,z))return null;
        TileEntity tile=w.func_147438_o(x,y,z);
        if(!(tile instanceof IGregTechTileEntity))return null;
        Object m=((IGregTechTileEntity)tile).getMetaTileEntity();
        return m instanceof StabilizerTile?(StabilizerTile)m:null;
    }
    static int sensors(World w,int x,int y,int z,int rotation){
        int flags=0;
        for(int i=0;i<SOCKETS;i++){
            int a=x+RiftControl.x(i,rotation),c=z+RiftControl.z(i,rotation);
            if(!w.func_72899_e(a,y,c))continue;
            StabilizerTile tile=pod(w,a,y,c);
            int state=tile==null?ABSENT:tile.faces(x,z)?tile.available():FAULT;
            flags|=state<<(3*i);
        }
        return flags;
    }
    static int count(int flags,int state){
        int n=0;for(int i=0;i<SOCKETS;i++)if(((flags>>>(3*i))&7)==state)n++;return n;
    }
    public static final class Rift {
        public int x,y,z,dimension,age,loss,links,power,size=HEIGHT;
        public long created,supply;
        public String id;
        String tester="";
        public boolean terminal;
        boolean warn;
        int warm,rotation=-1,target=DEFAULT_TARGET,paid,closing,outage,mask,draw,load;
        int sentMask;
        final Set<EntityPlayerMP> observers=new HashSet<>();
        final StabilizerTile[] candidates=new StabilizerTile[SOCKETS];
        long clock;
        double correction;
        int required(){return RiftControl.cores(stability());}
        public long escapeLimit(){return opened() && !terminal && closing==0 && warm>RECHECK?escape(loss):0;}
        // Capture machines share this budget on the server thread. No energy is created here.
        private long claimed;
        public long remainingEscape(){return Math.max(0,escapeLimit()-claimed);}
        public double height(){return RiftControl.height(loss/(double)LIMIT);}
        void regulate(){
            if(power==0){
                if(outage<RiftControl.GRACE)outage++;
                else loss=Math.min(LIMIT,loss+1);
                return;
            }
            outage=0;
            correction+=RiftControl.correction(stability()-target*12,power,load,clock);
            int step=(int)correction;
            correction-=step;
            loss=Math.max(0,Math.min(LIMIT,loss+step));
        }
        public int stability(){return LIMIT-loss;}
        int collapseTicks(){return stability()+Math.max(0,GRACE-outage);}
        int projectedRadius(){return radius(clock+collapseTicks());}
        public boolean opened(){return age>=RELEASE;}
        private NBTTagCompound write(){
            NBTTagCompound n=new NBTTagCompound();
            n.func_74768_a("releaseTicks",RELEASE);n.func_74778_a("tester",tester);
            n.func_74778_a("shot",id);n.func_74772_a("created",created);
            n.func_74768_a("x",x);n.func_74768_a("y",y);n.func_74768_a("z",z);n.func_74768_a("dimension",dimension);
            n.func_74768_a("age",age);n.func_74768_a("loss",loss);n.func_74768_a("size",size);
            n.func_74768_a("links",links);n.func_74768_a("power",power);n.func_74772_a("supply",supply);
            n.func_74768_a("orientation",rotation+1);n.func_74768_a("target",target);
            n.func_74768_a("paid",paid);n.func_74768_a("closing",closing);
            n.func_74768_a("outage",outage);n.func_74772_a("clock",clock);
            n.func_74780_a("correction",correction);
            n.func_74757_a("terminal",terminal);return n;
        }
        static Rift read(NBTTagCompound n){
            Rift r=new Rift();
            r.id=n.func_74779_i("shot");r.created=n.func_74763_f("created");
            r.x=n.func_74762_e("x");r.y=n.func_74762_e("y");r.z=n.func_74762_e("z");
            r.dimension=n.func_74762_e("dimension");r.age=n.func_74762_e("age");r.loss=n.func_74762_e("loss");
            r.rotation=n.func_74762_e("orientation")-1;
            if(r.rotation<0 || r.rotation>3)r.rotation=-1;
            r.target=n.func_74762_e("target");if(r.target<1 || r.target>100)r.target=DEFAULT_TARGET;
            r.paid=n.func_74762_e("paid");r.closing=n.func_74762_e("closing");
            r.outage=n.func_74762_e("outage");r.clock=n.func_74763_f("clock");
            r.correction=n.func_74769_h("correction");
            r.supply=n.func_74763_f("supply");r.terminal=n.func_74767_n("terminal");
            r.tester=n.func_74779_i("tester");
            if(n.func_74762_e("releaseTicks")==0)r.age=PulseTiming.migrate(r.age);
            r.loss=Math.max(0,Math.min(r.loss,LIMIT));
            r.age=Math.max(0,Math.min(r.age,RELEASE));
            r.size=(int)Math.round(r.height());
            // Loaded anchors must report live status again before any decay.
            return r;
        }
    }
    final List<Rift> records=new ArrayList<>();
    private final Map<String,Erosion> incidents=new LinkedHashMap<>();
    private final Deque<Erosion> work=new ArrayDeque<>();
    private boolean reconcile;
    public RiftLedger(String key){super(key);}
    public static RiftLedger get(World w){
        if(w.field_72995_K)throw new IllegalArgumentException("Server world required");
        String key="erul_rifts_"+w.field_73011_w.field_76574_g;
        RiftLedger l=(RiftLedger)w.func_72943_a(RiftLedger.class,key);
        if(l==null){l=new RiftLedger(key);w.func_72823_a(key,l);}
        return l;
    }
    @Override public void func_76184_a(NBTTagCompound n){
        incidents.clear();
        work.clear();
        NBTTagList history=n.func_150295_c("erosion",10);
        for(int i=0;i<history.func_74745_c();i++){
            Erosion blast=Erosion.read(history.func_150305_b(i));
            if(blast==null || incidents.putIfAbsent(blast.id,blast)!=null)continue;
            if(blast.unfinished())work.addLast(blast);
        }
        reconcile=true;
        records.clear();NBTTagList l=n.func_150295_c("rifts",10);
        Set<String> shots=new HashSet<>(incidents.keySet());
        for(int i=0;i<l.func_74745_c();i++){
            Rift r=Rift.read(l.func_150305_b(i));
            if(shots.add(r.id))records.add(r);
        }
    }
    @Override public void func_76187_b(NBTTagCompound n){
        NBTTagList history=new NBTTagList();
        for(Erosion blast:incidents.values())history.func_74742_a(blast.write());
        n.func_74782_a("erosion",history);
        NBTTagList l=new NBTTagList();for(Rift r:records)l.func_74742_a(r.write());n.func_74782_a("rifts",l);
    }
    public Rift near(int x,int y,int z){
        for(Rift r:records)if(x==r.x && y==r.y && z==r.z)return r;
        return null;
    }
    public Rift byId(String id){
        for(Rift r:records)if(r.id.equals(id))return r;
        return null;
    }
    /** Reserve up to requested points in this effective tick. Always resolve a live ID. */
    public long claimEscape(String id,long requested){
        if(requested<=0)return 0;
        Rift r=byId(id);
        if(r==null)return 0;
        long granted=Math.min(requested,r.remainingEscape());
        r.claimed+=granted;
        return granted;
    }
    boolean obstructed(int x,int y,int z){
        for(Rift r:records){
            if(Math.abs(y-r.y)<=HEIGHT && Math.hypot(x-r.x,z-r.z)<=2*OUTER)return true;
        }
        return false;
    }
    Rift commit(World w,int x,int y,int z,String shot){
        if(shot.isEmpty() || incidents.containsKey(shot) || obstructed(x,y,z))return null;
        for(Rift r:records)if(shot.equals(r.id))return null;
        Rift r=new Rift();r.x=x;r.y=y;r.z=z;r.dimension=w.field_73011_w.field_76574_g;
        r.loss=LIMIT-DEFAULT_TARGET*12;r.warm=RECHECK+1;r.id=shot;r.created=w.func_82737_E();r.rotation=0;
        records.add(r);func_76185_a();return r;
    }
    // Notification only. Cancellation cannot undo the server decision.
    public static final class Instability extends cpw.mods.fml.common.eventhandler.Event {
        public final String id;
        public final int dimension,x,y,z,radius;
        public final long release;
        public final List<String> hits;
        Instability(Erosion blast,int dimension){
            id=blast.id;this.dimension=dimension;x=blast.x;y=blast.y;z=blast.z;
            radius=blast.radius;release=blast.release;hits=blast.hits;
        }
    }
    // The last core is reserved only after this tick's power and accident decision.
    // When S rises across a price band, previously paid surplus is returned once.
    private void absorb(World w,Rift r){
        int need=r.required();
        double x=r.x+.5,y=r.y+.5,z=r.z+.5;
        if(r.paid>need){
            ItemStack surplus=Industry.Part.ANCHOR_CORE.stack();
            surplus.field_77994_a=r.paid-need;
            EntityItem refund=new EntityItem(w,x,y,z,surplus);
            if(!w.func_72838_d(refund))return;
            r.paid=need;
        }
        if(r.paid==need){r.closing=1;return;}
        AxisAlignedBB box=AxisAlignedBB.func_72330_a(x-18,y-HALF-1,z-18,x+18,y+HALF+1,z+18);
        for(Object o:w.func_72872_a(EntityItem.class,box)){
            EntityItem drop=(EntityItem)o;
            if(drop.field_70128_L)continue;
            ItemStack stack=drop.func_92059_d();
            if(stack==null || stack.field_77994_a<=0 || stack.func_77973_b()!=Industry.Part.ANCHOR_CORE.item())continue;
            double dx=drop.field_70165_t-x,dz=drop.field_70161_v-z;
            double distance=RiftControl.distance(dx,drop.field_70163_u-y,dz,r.loss/(double)LIMIT,w.func_82737_E()%72000);
            if(distance>2)continue;
            if(distance>.45){
                drop.func_70024_g(-dx*.055,.04,-dz*.055);
                continue;
            }
            int take=Math.min(stack.field_77994_a,need-r.paid);
            if(take==stack.field_77994_a)drop.func_70106_y();
            else{
                ItemStack excess=stack.func_77946_l();
                excess.field_77994_a-=take;
                drop.func_92058_a(excess);
            }
            r.paid+=take;
            if(r.paid==need){r.closing=1;break;}
        }
    }
    private void pay(World w,Rift r){
        int remaining=count(r.links,ACTIVE);
        if(remaining==0)return;
        for(int i=0;i<SOCKETS;i++){
            if(((r.links>>>(i*3))&7)!=ACTIVE)continue;
            r.candidates[i]=pod(w,r.x+RiftControl.x(i,r.rotation),r.y,r.z+RiftControl.z(i,r.rotation));
        }
        // Exclude brownouts before splitting cost, regardless of the order of sockets.
        while(remaining>0){
            int share=Math.min(CAPACITY,(r.load-r.draw+remaining-1)/remaining);
            int before=remaining;
            for(int i=0;i<SOCKETS;i++){
                StabilizerTile tile=r.candidates[i];
                if(tile!=null && tile.budget()<share){
                    r.candidates[i]=null;
                    r.links=(r.links&~(7<<(3*i)))|(UNPOWERED<<(3*i));
                    remaining--;
                }
            }
            if(before==remaining)break;
        }
        for(int i=0;i<SOCKETS;i++){
            StabilizerTile tile=r.candidates[i];
            if(tile==null)continue;
            r.candidates[i]=null;
            int cost=Math.min(CAPACITY,(r.load-r.draw+remaining-1)/remaining);
            remaining--;
            if(tile.take(cost)){
                r.draw+=cost;r.mask|=1<<i;r.power++;
            }else r.links=(r.links&~(7<<(3*i)))|(UNPOWERED<<(3*i));
        }
    }
    private void constrain(World w,Rift r){
        r.clock++;
        r.claimed=0;
        r.load=demand(r.clock,r.target);
        pay(w,r);
        r.regulate();
        r.size=(int)Math.round(r.height());
        if(r.loss>=LIMIT){
            r.terminal=true;
            return;
        }
        absorb(w,r);
        int left=r.collapseTicks();
        r.warn=r.power==0 && (r.outage==1 || left==WARN_TICKS || left==FINAL_WARN_TICKS);
    }
    private void detonate(World world,Rift r){
        Erosion blast=Erosion.freeze(world,r);
        incidents.put(blast.id,blast);
        work.addLast(blast);
        func_76185_a();
        FreeYazi.get(world).release(blast);
        PulseSignal.send(world,r.x,r.y,r.z,-2,0,blast.radius,0,r.id,false);
        for(String uuid:blast.hits){
            net.minecraft.entity.player.EntityPlayer player=world.func_152378_a(UUID.fromString(uuid));
            if(player instanceof EntityPlayerMP)ErosionImpact.get(world).begin((EntityPlayerMP)player,blast.id);
        }
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new Instability(blast,r.dimension));
    }
    private boolean orient(World w,Rift r){
        if(r.rotation>=0)return true;
        for(net.minecraftforge.common.util.ForgeDirection f:net.minecraftforge.common.util.ForgeDirection.VALID_DIRECTIONS){
            if(f.offsetY!=0)continue;
            int x=r.x+R*f.offsetX,z=r.z+R*f.offsetZ;
            if(!w.func_72899_e(x,r.y,z))return false;
            TileEntity t=w.func_147438_o(x,r.y,z);
            if(t instanceof gregtech.api.interfaces.tileentity.IGregTechTileEntity &&
                ((IGregTechTileEntity)t).getMetaTileEntity() instanceof PulseTile){
                r.rotation=RiftControl.rotation(f);return true;
            }
        }
        r.rotation=0;return true;
    }
    boolean openingLoaded(World w,Rift r){
        for(int x=(r.x-OUTER)>>4;x<=((r.x+OUTER)>>4);x++){
            for(int z=(r.z-OUTER)>>4;z<=((r.z+OUTER)>>4);z++){
                if(!w.func_72899_e(x<<4,r.y,z<<4))return false;
            }
        }
        return true;
    }
    void advance(World w){
        if(reconcile){
            // Independent saved-data files can be one save apart. Never replay a hit on load.
            FreeYazi stock=FreeYazi.get(w);
            if(records.removeIf(r->stock.released(r.id)))func_76185_a();
            for(Erosion blast:incidents.values())stock.release(blast);
            reconcile=false;
        }
        long now=w.func_82737_E();
        for(Iterator<Rift> it=records.iterator();it.hasNext();){
            Rift r=it.next();
            int before=r.age,paid=r.paid;
            boolean ready=r.warm>RECHECK;
            r.warn=false;
            r.mask=r.draw=r.power=r.load=0;
            if(!w.func_72899_e(r.x,r.y,r.z) || !orient(w,r)){
                r.warm=r.links=0;
                r.observers.clear();
                continue;
            }
            r.links=sensors(w,r.x,r.y,r.z,r.rotation);
            if(count(r.links,UNKNOWN)>0 || !openingLoaded(w,r))r.warm=0;
            else if(!r.terminal && ++r.warm>RECHECK){
                r.warm=RECHECK+1;
                if(!r.opened())r.age++;
                else if(r.closing==0){
                    constrain(w,r);
                    // Only the live transition can detonate. Pre-0.13 simulated terminals
                    // never enter this branch, even after the last machine is removed.
                    if(r.terminal){
                        it.remove();
                        detonate(w,r);
                        continue;
                    }
                }
                else if(++r.closing>CLOSE){
                    it.remove();func_76185_a();
                    PulseSignal.send(w,r.x,r.y,r.z,-1,0,0,0,r.id,false);
                    continue;
                }
                func_76185_a();
            }
            boolean transition=paid!=r.paid || ready!=(r.warm>RECHECK);
            boolean replay=before!=r.age || r.closing>0 && r.warm>RECHECK;
            boolean changed=r.warn || replay || transition || now%20==0 || now%5==0 && r.sentMask!=r.mask;
            if(changed)r.sentMask=r.mask;
            PulseSignal.sync(w,r,changed);
        }
        if(!work.isEmpty() && w instanceof WorldServer){
            Erosion blast=work.removeFirst();
            // Always allow the first loaded chunk. Only take spare time for adjacent chunks.
            long started = System.nanoTime();
            for (int cleared = 0; cleared < 4 && blast.unfinished(); cleared++) {
                if (cleared > 0 && System.nanoTime() - started >= 3_000_000L) break;
                if (!blast.step((WorldServer)w)) break;
                func_76185_a();
            }
            if(blast.unfinished())work.addLast(blast);
        }
    }
    private long lastTick=Long.MIN_VALUE;
    public static final class Events {
        @SubscribeEvent public void tick(TickEvent.WorldTickEvent e){
            if(e.phase==TickEvent.Phase.END && !e.world.field_72995_K){
                RiftLedger ledger=get(e.world);
                long tick=e.world.func_82737_E();
                if(ledger.lastTick==tick)return;
                ledger.lastTick=tick;
                ErosionImpact.get(e.world).advance(e.world,tick);
                ledger.advance(e.world);
                if (tick%10==0) YaziSignal.sample(e.world,tick);
                if(tick%FreeYazi.INTERVAL==0)FreeYazi.get(e.world).update(e.world,tick);
            }
        }
    }
}
