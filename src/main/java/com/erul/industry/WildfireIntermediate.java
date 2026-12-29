package com.erul.industry;

import java.util.Locale;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

/** Process streams stay separate from the engine, rocket and plasma fuel catalog. */
enum WildfireIntermediate {
    SLURRY, ACTIVATED, CULTURE, FILTRATE,
    HYDROGENATED, HEAVY, LIGHT, REFORMATE, BLEND,
    IGNITER, PROMOTER, CONCENTRATE, CHILLED;

    final String sprite = "wildfire_" + name().toLowerCase(Locale.ROOT);
    final Fluid fluid = new Fluid(Industry.ID + "." + sprite);

    FluidStack of(int amount) {
        return new FluidStack(fluid, amount);
    }
}
