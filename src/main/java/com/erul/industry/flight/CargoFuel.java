package com.erul.industry.flight;

import com.erul.industry.WildfireFlight;
import micdoodle8.mods.galacticraft.api.prefab.entity.EntityAutoRocket;
import micdoodle8.mods.galacticraft.planets.mars.entities.EntityCargoRocket;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = EntityCargoRocket.class, remap = false)
abstract class CargoFuel extends EntityAutoRocket {
    private CargoFuel(World world) { super(world); }

    // In GC 3.4.41 cargo inherits the always-false base check, unlike the passenger rockets.
    @Override public boolean hasValidFuel() {
        return super.hasValidFuel() || fuelTank.getFluidAmount() > 0 && (WildfireFlight.clean(this) || field_70170_p.field_72995_K);
    }
}
