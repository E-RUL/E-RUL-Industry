package com.erul.industry.mixin;

import com.erul.industry.halo.Ability;
import com.erul.industry.halo.Halo;
import crazypants.enderio.api.teleport.TravelSource;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Let Ender IO render and select its own anchors. Never supply an inventory item or energy. */
@Mixin(targets="crazypants.enderio.teleport.TravelController",remap=false)
public abstract class MixinHaloTravelTargets {
    @Inject(method="getTravelItemTravelSource",at=@At("RETURN"),cancellable=true)
    private void erul$haloTargets(EntityPlayer p,boolean inventory,CallbackInfoReturnable<TravelSource> result) {
        if (!inventory && result.getReturnValue()==null && p!=null && p.field_70170_p.field_72995_K
                && Halo.active(p,Ability.TELEPORT)) result.setReturnValue(TravelSource.TELEPORT_STAFF);
    }
}
