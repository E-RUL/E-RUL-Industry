package com.erul.industry;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/** One clock per online victim in the save's shared MapStorage. Independent of movement packets. */
public final class ErosionImpact extends WorldSavedData {
    static final int END=160, SYNC=10;
    private static final int DRAIN_START=140, DRAIN=END-DRAIN_START;
    private static final UUID LIMIT=UUID.fromString("b229a4f9-725a-4d28-a191-4fa9600c157a");
    private static final String KEY="erul_erosion_hits";
    private final Map<UUID,Hit> active=new HashMap<>();

    private static final class Hit {
        final String id;
        final long seed;
        final int deaths;
        int age;
        long lastTick=Long.MIN_VALUE;
        Hit(String id,long seed,int age,int deaths){
            this.id=id;
            this.seed=seed;
            this.age=age;
            this.deaths=deaths;
        }
    }
    public ErosionImpact(String name){super(name);}
    static ErosionImpact get(World world){
        ErosionImpact state=(ErosionImpact)world.func_72943_a(ErosionImpact.class,KEY);
        if(state==null){
            state=new ErosionImpact(KEY);
            world.func_72823_a(KEY,state);
        }
        return state;
    }
    @Override public void func_76184_a(NBTTagCompound n){
        active.clear();
        NBTTagList list=n.func_150295_c("victims",10);
        for(int i=0;i<list.func_74745_c();i++){
            NBTTagCompound row=list.func_150305_b(i);
            int age=row.func_74762_e("age");
            String shot=row.func_74779_i("shot");
            if(shot.isEmpty() || age<0)continue;
            // Earlier versions drained through tick 220. Keep overdue victims due on login.
            age=Math.min(age,END);
            UUID victim=new UUID(row.func_74763_f("most"),row.func_74763_f("least"));
            int deaths=row.func_74764_b("deaths")?row.func_74762_e("deaths"):-1;
            active.put(victim,new Hit(shot,row.func_74763_f("seed"),age,deaths));
        }
    }
    @Override public void func_76187_b(NBTTagCompound n){
        NBTTagList list=new NBTTagList();
        active.forEach((victim,hit)->{
            NBTTagCompound row=new NBTTagCompound();
            row.func_74772_a("most",victim.getMostSignificantBits());
            row.func_74772_a("least",victim.getLeastSignificantBits());
            row.func_74778_a("shot",hit.id);
            row.func_74772_a("seed",hit.seed);
            row.func_74768_a("age",hit.age);
            row.func_74768_a("deaths",hit.deaths);
            list.func_74742_a(row);
        });
        n.func_74782_a("victims",list);
    }
    static void register(){
        Events events=new Events();
        FMLCommonHandler.instance().bus().register(events);
        MinecraftForge.EVENT_BUS.register(events);
    }
    void begin(EntityPlayerMP player,String id){
        // Overlapping blasts cannot stack a modifier or postpone an existing death.
        UUID victim=player.func_110124_au();
        if(active.containsKey(victim) || ErosionDeath.dead(player))return;
        Hit hit=new Hit(id,ThreadLocalRandom.current().nextLong(),0,ErosionDeath.deaths(player));
        hit.lastTick=player.field_70170_p.func_82737_E();
        active.put(victim,hit);
        func_76185_a();
        ErosionDeath.phase(player,ErosionDeath.GUARDED);
        if(player.field_71070_bA!=player.field_71069_bz)player.func_71053_j();
        guardFall(player);
        PulseSignal.Impact.send(player,hit.seed,0);
    }
    private static void guardFall(EntityPlayerMP player){
        player.field_70143_R=0;
        player.field_70181_x=Math.max(-.06,player.field_70181_x);
        if(player.field_70163_u< -16)player.func_70634_a(player.field_70165_t,1,player.field_70161_v);
    }
    private static void limit(EntityPlayerMP player,int elapsed){
        IAttributeInstance health=player.func_110148_a(SharedMonsterAttributes.field_111267_a);
        AttributeModifier old=health.func_111127_a(LIMIT);
        if(old!=null)health.func_111124_b(old);
        if(elapsed<=0)return;
        health.func_111121_a(new AttributeModifier(LIMIT,"E-RUL erosion",-elapsed/(double)DRAIN,2).func_111168_a(false));
        if(player.func_110143_aJ()>player.func_110138_aP())player.func_70606_j(player.func_110138_aP());
    }
    void advance(World world,long tick){
        if(active.isEmpty())return;
        // Tick from the same world END as the rift, exactly once even on a dimension change.
        for(Object entity:world.field_73010_i.toArray()){
            if(!(entity instanceof EntityPlayerMP) || entity instanceof FakePlayer)continue;
            EntityPlayerMP player=(EntityPlayerMP)entity;
            UUID victim=player.func_110124_au();
            Hit hit=active.get(victim);
            if(hit==null || hit.lastTick==tick || player.field_70170_p!=world)continue;
            hit.lastTick=tick;
            func_76185_a();
            guardFall(player);
            if(hit.age<END)hit.age++;
            int age=hit.age;
            if(age>=END){
                // An intercepted call remains due, including across save/reload. A nested
                // death or respawn cannot settle another shot for the same account.
                if(ErosionDeath.execute(player) && active.remove(victim,hit)){
                    limit(player,0);
                    PulseSignal.Impact.send(player,hit.seed,END);
                }else if(tick%SYNC==0 && active.get(victim)==hit){
                    PulseSignal.Impact.send(player,hit.seed,END-1);
                }
                continue;
            }
            if(age==DRAIN_START)ErosionDeath.phase(player,ErosionDeath.DRAINING);
            if(age>DRAIN_START)limit(player,age-DRAIN_START);
            if(age%SYNC==0)PulseSignal.Impact.send(player,hit.seed,age);
        }
    }
    public static final class Events {
        private boolean affected(Entity entity){
            return entity instanceof EntityPlayerMP && !(entity instanceof FakePlayer)
                && get(entity.field_70170_p).active.containsKey(entity.func_110124_au());
        }
        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public void protect(LivingAttackEvent e){
            if(affected(e.entityLiving))e.setCanceled(true);
        }
        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public void premature(LivingDeathEvent e){
            if(ErosionDeath.dead(e.entityLiving) || !affected(e.entityLiving))return;
            e.setCanceled(true);
            if(e.entityLiving.func_110143_aJ()<=0)e.entityLiving.func_70606_j(1);
        }
        private void resume(Entity entity){
            if(!(entity instanceof EntityPlayerMP) || entity instanceof FakePlayer)return;
            EntityPlayerMP player=(EntityPlayerMP)entity;
            // A rescue handler can teleport the victim inside the synchronous death event.
            if(((ErosionDeath.Life)player).erul$erosionPhase()==ErosionDeath.SETTLING)return;
            ErosionImpact state=get(player.field_70170_p);
            UUID victim=player.func_110124_au();
            Hit hit=state.active.get(victim);
            // A disconnect on the death screen must restore zero, never run drops again.
            // A newer death statistic also fences an older world-data save after respawn.
            if(ErosionDeath.dead(player) || hit!=null && hit.deaths>=0 && ErosionDeath.deaths(player)>hit.deaths){
                if(state.active.remove(victim)!=null)state.func_76185_a();
                limit(player,0);
                PulseSignal.Impact.send(player,0,ErosionDeath.dead(player)?END:-1);
                return;
            }
            if(hit==null)return;
            ErosionDeath.phase(player,hit.age>=DRAIN_START?ErosionDeath.DRAINING:ErosionDeath.GUARDED);
            int age=Math.min(END-1,hit.age);
            limit(player,age-DRAIN_START);
            guardFall(player);
            PulseSignal.Impact.send(player,hit.seed,age);
        }
        @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){resume(e.player);}
        @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent e){resume(e.player);}
        @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent e){
            if(!(e.player instanceof EntityPlayerMP) || e.player instanceof FakePlayer)return;
            EntityPlayerMP player=(EntityPlayerMP)e.player;
            ErosionDeath.phase(player,ErosionDeath.NORMAL);
            limit(player,0);
            PulseSignal.Impact.send(player,0,-1);
            // PlayerAPI also replaces the entity when returning alive from the End.
            resume(player);
        }
    }
}
