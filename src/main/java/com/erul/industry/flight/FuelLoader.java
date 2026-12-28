package com.erul.industry.flight;

import com.erul.industry.WildfireFlight;
import micdoodle8.mods.galacticraft.api.entity.IFuelable;
import micdoodle8.mods.galacticraft.core.tile.TileEntityFuelLoader;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = TileEntityFuelLoader.class, remap = false)
abstract class FuelLoader {
    @Shadow public FluidTank fuelTank;

    @Redirect(method = "func_145845_h", require = 1, at = @At(value = "INVOKE",
        target = "Lmicdoodle8/mods/galacticraft/api/entity/IFuelable;addFuel(Lnet/minecraftforge/fluids/FluidStack;Z)I"))
    private int erul$fill(IFuelable target, FluidStack packet, boolean commit) {
        return WildfireFlight.transfer(target, packet, commit, fuelTank.getFluid());
    }
}
