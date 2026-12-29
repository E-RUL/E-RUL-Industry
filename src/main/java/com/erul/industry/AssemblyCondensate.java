package com.erul.industry;

import static gregtech.api.util.GTRecipeConstants.CONDENSATE_INPUT;
import static gregtech.api.util.GTRecipeConstants.NANITE_TIERS;

import gregtech.api.enums.CondensateType;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.NaniteTier;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraftforge.fluids.FluidStack;
import tectech.recipe.TecTechRecipeMaps;

/** Direct-feed BEC. Resolve the original generator ratio once at publication. There is no
 * second condensate inventory, prepaid network ticket or per-tick fluid request. */
public final class AssemblyCondensate {
    private AssemblyCondensate() {}

    static GTRecipe convert(GTRecipe source) {
        return convert(source, null);
    }

    static GTRecipe convert(GTRecipe source, GTRecipe previous) {
        FluidStack[] condensed = source.getMetadata(CONDENSATE_INPUT);
        NaniteTier[] steps = source.getMetadata(NANITE_TIERS);
        if (condensed == null || condensed.length == 0 || peak(steps) == 0
                || steps.length != source.mInputs.length || source.mOutputs.length != 1
                || source.mFluidOutputs.length != 0 || source.mSpecialItems != null) {
            throw new IllegalArgumentException("incomplete BEC operation");
        }

        List<FluidStack> inputs = new ArrayList<>();
        for (int i = 0; i < source.mFluidInputs.length; i++) {
            if (source.getFluidInputChance(i) != 10000) throw new IllegalArgumentException("random BEC fluid");
            add(inputs, source.mFluidInputs[i]);
        }
        for (FluidStack stack : combine(condensed)) {
            if (stack.tag != null) throw new IllegalArgumentException("tagged condensate");
            add(inputs, sourceFor(stack));
        }
        FluidStack[] directInputs = inputs.toArray(new FluidStack[0]);
        if (previous != null && Arrays.equals(steps, previous.getMetadata(NANITE_TIERS))
                && AssemblyWorks.sameFeed(previous, source, directInputs)) return previous;
        // copy() alone drops recipe metadata in this GT version. Preserve all step tiers
        // but never retain the original CONDENSATE_INPUT debit on the direct-feed map.
        GTRecipe copy = source.copy();
        GTRecipeBuilder builder = GTValues.RA.stdBuilder()
            .itemInputsUnsafe(copy.mInputs).itemOutputs(copy.mOutputs)
            .fluidInputs(directInputs)
            .metadata(NANITE_TIERS, steps.clone())
            .duration(source.mDuration).eut(source.mEUt).specialValue(source.mSpecialValue);
        if (source.isNBTSensitive) builder.nbtSensitive();
        if (source.mInputChances != null) builder.inputChances(source.mInputChances.clone());
        if (source.mOutputChances != null) builder.outputChances(source.mOutputChances.clone());
        return builder.build().orElseThrow(() -> new IllegalArgumentException("invalid direct-feed operation"));
    }

    // OTH uses additional condensates outside GT's enum. Only an actual, deterministic
    // generator recipe can identify their feed. Never infer it from a name or colour.
    public static FluidStack sourceFor(FluidStack stack) {
        CondensateType type = CondensateType.getCondensateType(stack.getFluid());
        if (type == null) return generatedSource(stack);
        FluidStack raw = type.getSourceFluid();
        if (raw == null || raw.getFluid() == null) throw new IllegalArgumentException("missing source fluid");
        FluidStack result = raw.copy();
        result.amount = litres(stack.amount, raw.amount, type.getUnit());
        return result;
    }

    private static FluidStack generatedSource(FluidStack target) {
        FluidStack feed = null;
        for (GTRecipe generator : TecTechRecipeMaps.condensateGeneratorRecipes.getAllRecipes()) {
            if (!AssemblyWorks.active(generator) || generator.mFluidOutputs.length != 1
                    || !target.isFluidEqual(generator.mFluidOutputs[0]) || generator.mFluidInputs.length != 1
                    || generator.mInputs.length != 0 || generator.mOutputs.length != 0
                    || generator.mSpecialItems != null || generator.mSpecialValue != 0
                    || generator.getFluidInputChance(0) != 10000 || generator.getFluidOutputChance(0) != 10000
                    || (generator.mAltFluidInputs != null && generator.mAltFluidInputs.length != 0)) continue;
            FluidStack raw = generator.mFluidInputs[0];
            if (raw == null || raw.tag != null || raw.getFluid() == null || raw.getFluid() == target.getFluid()
                    || raw.amount <= 0 || generator.mFluidOutputs[0].amount <= 0) continue;
            int amount = litres(target.amount, raw.amount, generator.mFluidOutputs[0].amount);
            if (feed != null && (!raw.isFluidEqual(feed) || feed.amount != amount)) {
                throw new IllegalArgumentException("ambiguous generator for " + target.getFluid().getName());
            }
            feed = raw.copy();
            feed.amount = amount;
        }
        if (feed == null) throw new IllegalArgumentException("unmapped condensate " + target.getFluid().getName());
        return feed;
    }

    static int litres(int amount, int source, int unit) {
        if (amount <= 0 || source <= 0 || unit <= 0) throw new IllegalArgumentException("invalid generator ratio");
        long numerator = (long) amount * source;
        if (numerator % unit != 0) throw new IllegalArgumentException("fractional source litre");
        return Math.toIntExact(numerator / unit);
    }

    static FluidStack[] combine(FluidStack[] fluids) {
        List<FluidStack> merged = new ArrayList<>();
        if (fluids != null) for (FluidStack f : fluids) add(merged, f);
        return merged.toArray(new FluidStack[0]);
    }

    private static void add(List<FluidStack> merged, FluidStack f) {
        if (f == null || f.getFluid() == null || f.amount <= 0) throw new IllegalArgumentException("invalid fluid");
        for (FluidStack existing : merged) {
            if (existing.isFluidEqual(f)) {
                existing.amount = Math.addExact(existing.amount, f.amount);
                return;
            }
        }
        merged.add(f.copy());
    }

    private static int peak(NaniteTier[] steps) {
        int peak = 0;
        if (steps != null) for (NaniteTier step : steps) {
            if (step == null || step.tier <= 0) return 0;
            peak = Math.max(peak, step.tier);
        }
        return peak;
    }

    static List<String> description(GTRecipe recipe) {
        return Arrays.asList("直接供原液，蜂群自动调阶", "需 T" + peak(recipe.getMetadata(NANITE_TIERS)) + " 或更高蜂群，不消耗");
    }

    static FactoryCharge prepare(MegaIndustry machine, GTRecipe recipe) {
        int required = peak(recipe.getMetadata(NANITE_TIERS));
        if (required <= 0) return FactoryCharge.blocked("缺少蜂群工序");
        return AssemblyWorks.gate("需 T" + required + " 或更高等级蜂群",
            () -> qualified(machine, required) ? Integer.MAX_VALUE : 0);
    }

    /** A real swarm retunes to every step up to its tier. Its presence is checked again at
     * admission, never reserved per lane. One normal MegaJob owns the entire native duration. */
    private static boolean qualified(MegaIndustry m, int required) {
        for (MTEHatch auxiliary : m.auxiliaries) {
            if (!(auxiliary instanceof MTEHatchNanite) || !auxiliary.isValid()) continue;
            MTEHatchNanite hatch = (MTEHatchNanite) auxiliary;
            if (hatch.getItemCount() <= 0) continue;
            NaniteTier available = NaniteTier.fromStack(hatch.getItemStack());
            if (available != null && available.tier >= required) return true;
        }
        return false;
    }
}
