package com.erul.industry;

import gregtech.api.recipe.RecipeMapBackendPropertiesBuilder;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** GT's AL list has per-slot alternatives, including alternatives with unequal costs.
 * The NEI visual map is deliberately never consulted. */
final class AssemblyLineBackend extends AssemblyWorks.FeedBackend {
    AssemblyLineBackend(RecipeMapBackendPropertiesBuilder builder) { super(builder); }

    static GTRecipe compile(RecipeAssemblyLine line) {
        return compile(line, null);
    }

    static GTRecipe compile(RecipeAssemblyLine line, GTRecipe previous) {
        if (line.mDuration <= 0 || line.mEUt <= 0 || line.mInputs == null || line.mInputs.length == 0
                || !valid(line.mOutput) || line.mOutput.field_77994_a <= 0) {
            throw new IllegalArgumentException("invalid AL operation");
        }
        FluidStack[] fluids = AssemblyCondensate.combine(line.mFluidInputs);
        if (previous instanceof Template && ((Template) previous).matches(line, fluids)) {
            // CutCorners rewrites native AL timings in place after loadComplete.
            previous.mDuration = line.mDuration;
            previous.mEUt = line.mEUt;
            return previous;
        }
        ItemStack[][] options = new ItemStack[line.mInputs.length][];
        ItemStack[] inputs = new ItemStack[options.length];
        for (int i = 0; i < inputs.length; i++) {
            ItemStack[] choices = line.mOreDictAlt != null && i < line.mOreDictAlt.length ? line.mOreDictAlt[i] : null;
            if (choices == null || choices.length == 0) {
                if (!valid(line.mInputs[i])) throw new IllegalArgumentException("empty AL input " + i);
                inputs[i] = line.mInputs[i].func_77946_l();
            } else {
                options[i] = Arrays.stream(choices).filter(AssemblyLineBackend::valid)
                    .map(ItemStack::func_77946_l).toArray(ItemStack[]::new);
                if (options[i].length == 0) throw new IllegalArgumentException("empty AL alternatives " + i);
                inputs[i] = options[i][0].func_77946_l();
            }
        }
        return new Template(line, inputs, options, fluids);
    }

    private static boolean valid(ItemStack s) {
        return s != null && s.func_77973_b() != null && s.field_77994_a >= 0;
    }

    static RecipeAssemblyLine source(GTRecipe recipe) {
        return recipe instanceof Bound ? ((Bound) recipe).line : null;
    }

    @Override protected void reunify(GTRecipe recipe) {
        // Native AL choices and the researched output are exact stacks, including after a GT reInit.
    }

    /** Bind only the slot-index hits to actual paid stacks for both Jingwei and manual input. */
    @Override protected Stream<GTRecipe> lookupCandidateStream(ItemStack[] items, FluidStack[] fluids) {
        Stock stock = new Stock(items);
        return super.lookupCandidateStream(items, fluids).distinct().filter(r -> r instanceof Template
                && r.mEnabled && !r.mFakeRecipe)
            .flatMap(r -> ((Template) r).bind(stock));
    }

    @Override protected void cache(ItemStack[] items, FluidStack[] fluids, GTRecipe recipe) {
        // A matching item type alone doesn't say how many instances of each AL slot can be paid.
    }

    /** Once per lookup, shared read-only by all matching GT candidates. */
    private static final class Stock {
        final List<ItemStack> types = new ArrayList<>();
        final long[] totals;
        boolean probe;

        Stock(ItemStack[] provided) {
            totals = new long[provided.length];
            Map<GTUtility.ItemId, Integer> index = new HashMap<>();
            for (ItemStack stack : provided) {
                if (!valid(stack) || stack.field_77994_a == 0) continue;
                GTUtility.ItemId id = GTUtility.ItemId.createWithoutNBT(stack);
                Integer i = index.get(id);
                if (i == null) {
                    i = types.size();
                    index.put(id, i);
                    types.add(stack);
                }
                totals[i] += stack.field_77994_a;
                // Jingwei may mix paid counts with one-item supply probes. Its bill and
                // GT's own query filter each recheck amounts before a job can be admitted.
                if (stack.field_77994_a == 1) probe = true;
            }
        }
    }

    private static final class Template extends GTRecipe_WithAlt {
        final RecipeAssemblyLine line;

        Template(RecipeAssemblyLine line, ItemStack[] inputs, ItemStack[][] alternatives, FluidStack[] fluids) {
            // Legacy GTRecipe constructors unify all supplied stacks in place. Keep the exact
            // AL item IDs (and the output's research NBT) isolated from that legacy path.
            super(false, null, null, null, null, null, null, null, fluids, null,
                line.mDuration, line.mEUt, 0, alternatives, null);
            this.line = line;
            mInputs = inputs;
            mOutputs = new ItemStack[]{line.mOutput.func_77946_l()};
            mCanBeBuffered = false;
        }

        boolean matches(RecipeAssemblyLine source, FluidStack[] fluids) {
            if (line != source || mInputs.length != source.mInputs.length
                    || !ItemStack.func_77989_b(mOutputs[0], source.mOutput)
                    || !AssemblyWorks.sameFluids(mFluidInputs, fluids)) return false;
            for (int i = 0; i < mInputs.length; i++) {
                ItemStack[] choices = source.mOreDictAlt != null && i < source.mOreDictAlt.length
                    ? source.mOreDictAlt[i] : null;
                if (choices == null || choices.length == 0) {
                    if (mOreDictAlt[i] != null || !ItemStack.func_77989_b(mInputs[i], source.mInputs[i])) return false;
                } else {
                    if (mOreDictAlt[i] == null || mOreDictAlt[i].length != choices.length) return false;
                    for (int j = 0; j < choices.length; j++) {
                        if (!ItemStack.func_77989_b(mOreDictAlt[i][j], choices[j])) return false;
                    }
                }
            }
            return true;
        }

        Stream<GTRecipe> bind(Stock stock) {
            List<ItemStack> types = stock.types;
            int[][] amounts = new int[mInputs.length][types.size()];
            for (int slot = 0; slot < amounts.length; slot++) {
                boolean any = false;
                for (int t = 0; t < types.size(); t++) {
                    int amount = RecipeAssemblyLine.getMatchedIngredientAmount(types.get(t), mInputs[slot], mOreDictAlt[slot]);
                    amounts[slot][t] = amount;
                    any |= amount >= 0;
                }
                if (!any) return Stream.empty();
            }
            return StreamSupport.stream(new Choices(this, types, amounts, stock.totals.clone(), stock.probe), false);
        }
    }

    /** Odometer with prefix pruning. Interchangeable slots use nondecreasing type indices,
     * so e.g. eight identical circuit slots do not yield 8! permutations of the same bill. */
    private static final class Choices extends Spliterators.AbstractSpliterator<GTRecipe> {
        private final Template template;
        private final List<ItemStack> types;
        private final int[][] amounts;
        private final int[] previous, selected;
        private final long[] room;
        private final boolean probe;
        private int slot, steps;

        Choices(Template template, List<ItemStack> types, int[][] amounts, long[] totals, boolean probe) {
            super(Long.MAX_VALUE, ORDERED | NONNULL);
            this.template = template;
            this.types = types;
            this.amounts = amounts;
            this.room = totals;
            this.probe = probe;
            previous = new int[amounts.length];
            selected = new int[amounts.length];
            Arrays.fill(selected, -1);
            for (int i = 0; i < amounts.length; i++) {
                int j = i - 1;
                while (j >= 0 && !Arrays.equals(amounts[i], amounts[j])) j--;
                previous[i] = j;
            }
        }

        @Override public boolean tryAdvance(Consumer<? super GTRecipe> action) {
            // Bound pathological all-ores inventories without ever admitting an unpaid choice.
            while (slot >= 0 && ++steps <= 16384) {
                int t = selected[slot];
                if (t >= 0) room[t] += amounts[slot][t];
                else if (previous[slot] >= 0) t = selected[previous[slot]] - 1;
                while (++t < types.size()) {
                    int n = amounts[slot][t];
                    if (n >= 0 && (probe || n <= room[t])) break;
                }
                if (t == types.size()) {
                    selected[slot--] = -1;
                    continue;
                }
                selected[slot] = t;
                room[t] -= amounts[slot][t];
                if (slot + 1 < amounts.length) {
                    slot++;
                    continue;
                }
                ItemStack[] inputs = new ItemStack[amounts.length];
                for (int i = 0; i < inputs.length; i++) {
                    ItemStack type = types.get(selected[i]);
                    inputs[i] = new ItemStack(type.func_77973_b(), amounts[i][selected[i]], type.func_77960_j());
                }
                action.accept(new Bound(template, inputs));
                return true;
            }
            return false;
        }
    }

    /** GT normally unifies inputs through ore associations. Here the source AL already
     * selected the exact admissible item and its cost. Keep that choice through GT and ME. */
    private static final class Bound extends GTRecipe {
        final RecipeAssemblyLine line;

        Bound(Template template, ItemStack[] inputs) {
            super(false, null, null, null, null, null, null, null, template.mFluidInputs.clone(), null,
                template.mDuration, template.mEUt, 0);
            line = template.line;
            mInputs = inputs;
            mOutputs = template.mOutputs;
            mCanBeBuffered = false;
            setRecipeCategory(template.getRecipeCategory());
        }

        @Override protected RecipeItemInput[] buildItemInputCache() {
            List<RecipeItemInput> costs = new ArrayList<>();
            for (ItemStack stack : mInputs) {
                RecipeItemInput match = null;
                for (RecipeItemInput cost : costs) if (cost.matchesType(stack)) { match = cost; break; }
                if (match == null) {
                    // No real ore ID is registered at MAX_VALUE. GT therefore uses only its
                    // explicit-alternative matcher, with AL's native ignore-NBT comparison.
                    costs.add(new RecipeItemInput(Integer.MAX_VALUE, stack, stack.field_77994_a,
                        false, new ItemStack[]{stack}));
                } else {
                    match.inputAmount = Math.addExact(match.inputAmount, stack.field_77994_a);
                    match.chanceWeightedAmount = match.inputAmount;
                }
            }
            return costs.toArray(new RecipeItemInput[0]);
        }
    }
}
