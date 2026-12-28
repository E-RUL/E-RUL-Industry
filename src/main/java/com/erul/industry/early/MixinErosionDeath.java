package com.erul.industry.early;

import com.erul.industry.ErosionDeath;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=EntityPlayerMP.class,remap=false)
abstract class MixinErosionDeath {
    @Redirect(method={"func_70645_a","localOnDeath"},require=1,
        at=@At(value="INVOKE",target="Lnet/minecraftforge/common/ForgeHooks;onLivingDeath(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/util/DamageSource;)Z"))
    private boolean erul$deathGate(EntityLivingBase entity,DamageSource source){
        return ErosionDeath.cancel(entity,source);
    }
    @Inject(method={"func_70645_a","localOnDeath"},require=0,
        at=@At(value="INVOKE",target="Lnet/minecraft/util/CombatTracker;func_94549_h()V",shift=At.Shift.AFTER))
    private void erul$deathFinished(DamageSource source,CallbackInfo call){
        ErosionDeath.finished((EntityPlayerMP)(Object)this,source);
    }

    // Persist the old body only. A respawn clone does not inherit this top-level NBT key.
    @Inject(method="func_70014_b",at=@At("TAIL"),require=1)
    private void erul$writeDeath(NBTTagCompound tag,CallbackInfo call){
        if(((ErosionDeath.Life)this).erul$erosionPhase()==ErosionDeath.DEAD){
            tag.func_74757_a("erulErosionDead",true);
        }
    }
    @Inject(method="func_70037_a",at=@At("TAIL"),require=1)
    private void erul$readDeath(NBTTagCompound tag,CallbackInfo call){
        if(tag.func_74767_n("erulErosionDead"))ErosionDeath.phase((EntityPlayerMP)(Object)this,ErosionDeath.DEAD);
    }
}
