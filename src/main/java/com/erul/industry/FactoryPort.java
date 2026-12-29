package com.erul.industry;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Server-thread connection between a pattern provider (or its mirror) and a factory. */
public interface FactoryPort {
    /** All physically connected stages, including locked stages. Empty means detach this endpoint. */
    default void heartbeat(MegaIndustry machine, RecipeMap<?>[] supported) {}

    /** Only compatible orders. Tokens are short-lived and cannot be saved across ticks. */
    Iterable<Order> ready(RecipeMap<?>[] supported);

    /** Return the quantity accepted, leaving ownership of the remainder with the machine. */
    long returnItem(ItemStack sample, long amount);
    long returnFluid(FluidStack sample, long amount);
    default long returnEssentia(String tag, long amount) { return 0; }

    interface Order {
        RecipeMap<?> map();
        GTRecipe recipe();
        /** Read-only estimate in individual GT operations, including shared supplies. */
        int available(int limit);
        /** Revalidate the order and debit this many operations exactly once before starting. */
        boolean claim(int count);
    }
}
