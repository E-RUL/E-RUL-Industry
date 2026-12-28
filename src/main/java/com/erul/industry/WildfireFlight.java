package com.erul.industry;

import galaxyspace.core.entity.rocket.*;
import java.util.Arrays;
import static com.erul.industry.Industry.WILDFIRE;
import static gregtech.api.enums.TierEU.*;
import net.minecraftforge.fluids.Fluid;
import micdoodle8.mods.galacticraft.api.entity.IFuelable;
import micdoodle8.mods.galacticraft.api.prefab.entity.EntityAutoRocket;
import micdoodle8.mods.galacticraft.api.recipe.RocketFuels;
import micdoodle8.mods.galacticraft.api.tile.IFuelDock;
import micdoodle8.mods.galacticraft.core.entities.EntityTier1Rocket;
import micdoodle8.mods.galacticraft.planets.asteroids.entities.EntityTier3Rocket;
import micdoodle8.mods.galacticraft.planets.mars.entities.EntityCargoRocket;
import micdoodle8.mods.galacticraft.planets.mars.entities.EntityTier2Rocket;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

/** GC stores generic tank units and transfers only their count to the rocket item. */
public final class WildfireFlight {
    enum Grade {
        CRUDE(WILDFIRE[0], WILDFIRE[6], 1, 4096, RECIPE_HV),
        REFINED(WILDFIRE[1], WILDFIRE[7], 2, 12288, RECIPE_EV),
        STANDARD(WILDFIRE[2], WILDFIRE[8], 4, 35100, RECIPE_IV);

        final Fluid base, assimilated;
        final int units, heat;
        final long voltage;

        Grade(Fluid base, Fluid assimilated, int units, int heat, long voltage) {
            this.base = base;
            this.assimilated = assimilated;
            this.units = units;
            this.heat = heat;
            this.voltage = voltage;
        }
    }

    private static final String CLEAN = "erulWildfire";

    static void register() {
        for (Class<? extends IFuelable> type : Arrays.asList(EntityTier1Rocket.class, EntityTier2Rocket.class,
                EntityTier3Rocket.class, EntityTier4Rocket.class, EntityTier5Rocket.class, EntityTier6Rocket.class,
                EntityTier7Rocket.class, EntityTier8Rocket.class, EntityCargoRocket.class)) {
            for (Grade grade : Grade.values()) {
                RocketFuels.addFuel(type, grade.base);
                RocketFuels.addFuel(type, grade.assimilated);
            }
        }
    }

    public static boolean isCrude(FluidStack fuel) {
        return fuel != null && (fuel.getFluid() == Grade.CRUDE.base || fuel.getFluid() == Grade.CRUDE.assimilated);
    }

    public static boolean isLiquidFuel(FluidStack fuel) {
        return units(fuel) > 0;
    }

    static int units(FluidStack stack) {
        if (stack == null) return 0;
        for (Grade grade : Grade.values()) {
            if (stack.getFluid() == grade.base || stack.getFluid() == grade.assimilated) return grade.units;
        }
        return 0;
    }

    public static boolean clean(EntityAutoRocket rocket) {
        FluidStack tank = rocket.fuelTank.getFluid();
        return tank != null && tank.tag != null && tank.tag.func_74767_n(CLEAN);
    }

    public static int pollutionTier(int tier, EntityAutoRocket rocket) {
        return clean(rocket) ? 0 : tier;
    }

    // Called after GC validates the docked class. The loader drains the returned source litres.
    public static int transfer(IFuelable target, FluidStack packet, boolean commit, FluidStack source) {
        Object entity = target instanceof IFuelDock ? ((IFuelDock)target).getDockedEntity() : target;
        if (!(entity instanceof EntityAutoRocket)) return target.addFuel(packet, commit);
        EntityAutoRocket rocket = (EntityAutoRocket)entity;
        int scale = units(source);
        boolean pure = scale > 0 && (rocket.fuelTank.getFluidAmount() == 0 || clean(rocket));
        if (scale > 0) {
            int litres = Math.min(source.amount, packet.amount);
            if (litres <= 0) return 0;
            packet = new FluidStack(packet, (int)Math.min((long)litres * scale, Integer.MAX_VALUE));
        }
        int accepted = target.addFuel(packet, commit);
        if (commit && accepted > 0) {
            FluidStack tank = rocket.fuelTank.getFluid();
            if (pure) {
                if (tank.tag == null) tank.tag = new NBTTagCompound();
                tank.tag.func_74757_a(CLEAN, true);
            } else if (clean(rocket)) {
                tank.tag.func_82580_o(CLEAN);
                if (tank.tag.func_82582_d()) tank.tag = null;
            }
        }
        // A non-divisible final top-off consumes the last litre only once.
        return scale == 0 || accepted <= 0 ? accepted : 1 + (accepted - 1) / scale;
    }
}
