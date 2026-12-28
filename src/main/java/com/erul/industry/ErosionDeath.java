package com.erul.industry;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ForgeHooks;

/** Per entity instance, not per account. Respawn creates a new, unmarked player. */
public final class ErosionDeath {
    public static final int NORMAL=0, GUARDED=1, DRAINING=2, SETTLING=3, DEAD=4;
    public interface Life {
        int erul$erosionPhase();
        void erul$erosionPhase(int phase);
    }
    public static boolean protection(boolean enabled,Entity entity){
        return enabled && (!(entity instanceof Life) || ((Life)entity).erul$erosionPhase()<DRAINING);
    }
    public static boolean dead(Entity entity){
        return entity instanceof Life && ((Life)entity).erul$erosionPhase()>=SETTLING;
    }
    public static void phase(EntityPlayer player,int phase){
        ((Life)player).erul$erosionPhase(phase);
        // The vanilla watcher is authoritative for both the health packet and entity metadata.
        if(phase>=SETTLING)player.func_70096_w().func_75692_b(6,Float.valueOf(0));
    }
    private static final class Source extends DamageSource {
        final EntityPlayerMP victim;
        boolean admitted,finished;
        Source(EntityPlayerMP victim){super("outOfWorld");this.victim=victim;}
    }
    static int deaths(EntityPlayerMP player){
        return player.func_147099_x().func_77444_a(StatList.field_75960_y);
    }
    static boolean execute(EntityPlayerMP victim){
        if(((Life)victim).erul$erosionPhase()!=DRAINING)return false;
        int before=deaths(victim);
        float health=victim.func_110143_aJ();
        Source source=new Source(victim);
        victim.func_70645_a(source);
        // A return from a cancelled wrapper is not proof of death. Only the native body
        // can reach its final combat reset or advance stat.deaths after processing drops.
        if(!source.finished && deaths(victim)<=before){
            // An early return before the native settlement must not leave a zero-health
            // body able to request a respawn. The same hit remains due on the server.
            if(source.admitted){
                phase(victim,DRAINING);
                victim.func_70096_w().func_75692_b(6,Float.valueOf(health));
            }
            return false;
        }
        phase(victim,DEAD);
        return true;
    }
    /** Called at the server player's Forge gate, including the PlayerAPI local implementation. */
    public static boolean cancel(EntityLivingBase entity,DamageSource damage){
        if(dead(entity))return true;
        if(!(damage instanceof Source))return ForgeHooks.onLivingDeath(entity,damage);
        Source source=(Source)damage;
        if(source.victim!=entity || source.admitted || ((Life)entity).erul$erosionPhase()!=DRAINING)return true;
        source.admitted=true;
        phase(source.victim,SETTLING);
        // Preserve the Forge notification, but a rescue listener cannot cancel this one death.
        ForgeHooks.onLivingDeath(entity,damage);
        phase(source.victim,SETTLING);
        return false;
    }
    public static void finished(EntityPlayerMP player,DamageSource damage){
        if(!(damage instanceof Source))return;
        Source source=(Source)damage;
        if(source.victim==player && source.admitted)source.finished=true;
    }
}
