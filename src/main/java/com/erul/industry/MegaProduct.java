package com.erul.industry;

import appeng.api.storage.data.IAEStack;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.ParallelHelper;
import gregtech.common.tileentities.machines.outputme.MTEHatchOutputBusME;
import gregtech.common.tileentities.machines.outputme.MTEHatchOutputME;
import gregtech.common.tileentities.machines.outputme.base.MTEHatchOutputMEBase;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

/** A representative stack always has size one. The actual quantity never enters the stack's NBT count. */
final class MegaProduct {
    final ItemStack item;
    final FluidStack fluid;
    final String aspect;
    final long initial;
    long left;

    private MegaProduct(ItemStack item, FluidStack fluid, long left) {
        this(item, fluid, null, left);
    }

    private MegaProduct(ItemStack item, FluidStack fluid, String aspect, long left) {
        this.item = item;
        this.aspect = aspect;
        this.fluid = fluid;
        this.initial = this.left = left;
        if (item != null) item.field_77994_a = 1;
        if (fluid != null) fluid.amount = 1;
    }

    private static int fit(int limit, int size, int chance) {
        if (chance <= 10000 || size <= 0) return limit;
        long worst = size * ((chance + 9999L) / 10000L);
        return (int) Math.min(limit, Long.MAX_VALUE / worst);
    }

    // Bound even guaranteed multi-roll outputs before any resources are committed.
    static int capacity(GTRecipe recipe, int limit) {
        for (int i = 0; i < recipe.mOutputs.length; i++) {
            ItemStack stack = recipe.mOutputs[i];
            if (stack != null) limit = fit(limit, stack.field_77994_a, recipe.getOutputChance(i));
        }
        for (int i = 0; i < recipe.mFluidOutputs.length; i++) {
            FluidStack stack = recipe.mFluidOutputs[i];
            if (stack != null) limit = fit(limit, stack.amount, recipe.getFluidOutputChance(i));
        }
        return limit;
    }

    private static long roll(int chance, int count, int size) {
        if (chance <= 0 || size <= 0) return 0;
        // GT's integral helper multiplies the guaranteed part as an int. Split it before sampling.
        long hits = (long) (chance / 10000) * count;
        if (chance % 10000 != 0) hits += ParallelHelper.calculateIntegralChancedOutputMultiplier(chance % 10000, count);
        return Math.multiplyExact(hits, size);
    }

    static List<MegaProduct> roll(GTRecipe recipe, int count) {
        List<MegaProduct> products = new ArrayList<>();
        if (recipe instanceof EssentiaWorks.Smelt) {
            ((EssentiaWorks.Smelt) recipe).aspects.forEach((tag, n) ->
                products.add(new MegaProduct(null, null, tag, (long) n * count)));
        }
        for (int i = 0; i < recipe.mOutputs.length; i++) {
            ItemStack stack = recipe.mOutputs[i];
            if (stack == null) continue;
            long amount = roll(recipe.getOutputChance(i), count, stack.field_77994_a);
            if (amount > 0) products.add(new MegaProduct(stack.func_77946_l(), null, amount));
        }
        for (int i = 0; i < recipe.mFluidOutputs.length; i++) {
            FluidStack stack = recipe.mFluidOutputs[i];
            if (stack == null) continue;
            long amount = roll(recipe.getFluidOutputChance(i), count, stack.amount);
            if (amount > 0) products.add(new MegaProduct(null, stack.copy(), amount));
        }
        return products;
    }

    // The lane reserves its own complete batch buffer. Check each external route before opening the batch.
    static boolean routes(MegaIndustry machine, GTRecipe recipe) {
        if (recipe instanceof EssentiaWorks.Smelt)
            return ((EssentiaWorks.Smelt) recipe).aspects.keySet().stream()
                .allMatch(tag -> EssentiaWorks.local(machine, tag, 1, true) == 1);
        for (ItemStack stack : recipe.mOutputs) {
            if (stack != null && !new MegaProduct(stack.func_77946_l(), null, 1).sendLocal(machine, true)) return false;
        }
        for (FluidStack stack : recipe.mFluidOutputs) {
            if (stack != null && !new MegaProduct(null, stack.copy(), 1).sendLocal(machine, true)) return false;
        }
        return true;
    }

    void returnTo(FactoryPort port) {
        long sent;
        if (aspect != null) sent = port.returnEssentia(aspect, left);
        else if (item != null) sent = port.returnItem(item.func_77946_l(), left);
        else sent = port.returnFluid(fluid.copy(), left);
        left -= MegaMath.accepted(left, sent);
    }

    boolean sendLocal(MegaIndustry machine, boolean simulate) {
        if (left == 0) return true;
        if (aspect != null) {
            left -= EssentiaWorks.local(machine, aspect, left, simulate);
            return left == 0;
        }
        // Only ordinary inputs may use the controller's GT outputs, preferring matching locked outputs.
        if (item != null) {
            GTUtility.ItemId key = GTUtility.ItemId.createNoCopy(item);
            for (int pass = 0; pass < 2; pass++) for (MTEHatchOutputBus bus : machine.mOutputBusses) {
                if (!bus.isValid() || bus.isFiltered() != (pass == 0) || (pass == 0 && !bus.isFilteredToItem(key))) continue;
                if (bus instanceof MTEHatchOutputBusME) {
                    left -= insert(((MTEHatchOutputBusME) bus).getProvider(), AEItemStack.create(item), simulate);
                } else {
                    ItemStack offer = item.func_77946_l();
                    int size = (int) Math.min(left, Integer.MAX_VALUE);
                    offer.field_77994_a = size;
                    bus.storePartial(offer, simulate);
                    left -= MegaMath.accepted(size, (long) size - offer.field_77994_a);
                }
                if (left == 0) return true;
            }
        } else {
            GTUtility.FluidId key = GTUtility.FluidId.create(fluid);
            for (int pass = 0; pass < 2; pass++) for (MTEHatchOutput hatch : machine.mOutputHatches) {
                if (!hatch.isValid() || hatch.isFiltered() != (pass == 0) || (pass == 0 && !hatch.isFilteredToFluid(key))) continue;
                if (!hatch.canStoreFluid(fluid)) continue;
                if (hatch instanceof MTEHatchOutputME) {
                    left -= insert(((MTEHatchOutputME) hatch).getProvider(), AEFluidStack.create(fluid), simulate);
                } else {
                    FluidStack offer = fluid.copy();
                    int size = (int) Math.min(left, Integer.MAX_VALUE);
                    offer.amount = size;
                    hatch.storePartial(offer, simulate);
                    left -= MegaMath.accepted(size, (long) size - offer.amount);
                }
                if (left == 0) return true;
            }
        }
        return false;
    }

    private <T extends IAEStack<T>> long insert(MTEHatchOutputMEBase<T> provider, T stack, boolean simulate) {
        long limit = provider.getCheckMode() ? provider.getPhysicalSpace() : Long.MAX_VALUE - provider.getCachedAmount();
        long size = Math.min(left, limit);
        if (size <= 0) return 0;
        stack.setStackSize(size);
        provider.storePartial(stack, simulate);
        return MegaMath.accepted(size, size - stack.getStackSize());
    }

    NBTTagCompound save() {
        NBTTagCompound nbt = new NBTTagCompound();
        if (item != null) nbt.func_74782_a("item", item.func_77955_b(new NBTTagCompound()));
        else if (fluid != null) nbt.func_74782_a("fluid", fluid.writeToNBT(new NBTTagCompound()));
        else nbt.func_74778_a("aspect", aspect);
        nbt.func_74772_a("left", left);
        nbt.func_74772_a("initial", initial);
        return nbt;
    }

    static MegaProduct load(NBTTagCompound nbt) {
        ItemStack item = nbt.func_74764_b("item") ? ItemStack.func_77949_a(nbt.func_74775_l("item")) : null;
        FluidStack fluid = nbt.func_74764_b("fluid") ? FluidStack.loadFluidStackFromNBT(nbt.func_74775_l("fluid")) : null;
        long left = nbt.func_74763_f("left");
        String aspect = nbt.func_74779_i("aspect");
        if ((item == null && fluid == null && aspect.isEmpty()) || left <= 0) return null;
        MegaProduct product = new MegaProduct(item, fluid, item == null && fluid == null ? aspect : null,
            Math.max(left, nbt.func_74763_f("initial")));
        product.left = left;
        return product;
    }
}
