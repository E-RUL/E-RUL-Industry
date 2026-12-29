package com.erul.industry;

import gregtech.api.objects.ItemData;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBackendPropertiesBuilder;
import gregtech.api.recipe.lookup.GTFluidLookupIngredient;
import gregtech.api.recipe.lookup.GTItemDataLookupIngredient;
import gregtech.api.recipe.lookup.GTItemStackLookupIngredient;
import gregtech.api.recipe.lookup.GTOreDictLookupIngredient;
import gregtech.api.recipe.lookup.GTRecipeLookupIngredient;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Private imported maps only. Each input slot owns one bit, shared by all of its
 * lookup keys. No node or recipe is allocated for a combination of different slots.
 * GT still owns the categories, input filters, final matching, predicates and debit. */
class AssemblyIndexBackend extends RecipeMapBackend {
    private final Map<GTRecipeLookupIngredient, List<Integer>> postings = new HashMap<>();
    private final List<Row> rows = new ArrayList<>();
    private int slots;

    AssemblyIndexBackend(RecipeMapBackendPropertiesBuilder builder) { super(builder); }

    private static final class Row {
        final GTRecipe recipe;
        final int first, end;

        Row(GTRecipe recipe, int first, int end) {
            this.recipe = recipe;
            this.first = first;
            this.end = end;
        }
    }

    @Override public GTRecipe compileRecipe(GTRecipe recipe) {
        // GT 5.09.54.279 couples category registration and containsInput to a private
        // addRecipeToLookup. The builder's skip flag suppresses only that last step.
        // Only our map's own recipe is passed here, never its upstream source.
        if (recipe.mFakeRecipe) return super.compileRecipe(recipe);
        GTRecipe result;
        recipe.mFakeRecipe = true;
        try {
            result = super.compileRecipe(recipe);
        } finally {
            recipe.mFakeRecipe = false;
        }
        index(recipe);
        return result;
    }

    private void post(GTRecipeLookupIngredient key) {
        List<Integer> ids = postings.computeIfAbsent(key, k -> new ArrayList<>(1));
        if (ids.isEmpty() || ids.get(ids.size() - 1) != slots) ids.add(slots);
    }

    private void item(ItemStack stack, boolean sensitive) {
        if (stack == null) return;
        post(GTItemStackLookupIngredient.fromRecipe(stack, sensitive));
        ItemData data = GTOreDictUnificator.getAssociation(stack);
        if (data != null && data.hasValidPrefixMaterialData()) post(GTItemDataLookupIngredient.fromItemData(data));
    }

    private void variant(ItemStack stack, boolean sensitive) {
        if (stack == null) return;
        item(stack, sensitive);
        ItemStack unified = GTOreDictUnificator.get_nocopy(true, stack);
        if (unified != stack) item(unified, sensitive);
    }

    private void index(GTRecipe recipe) {
        int first = slots;
        GTRecipe_WithAlt alt = recipe instanceof GTRecipe_WithAlt ? (GTRecipe_WithAlt) recipe : null;
        if (recipe.mInputs != null) for (int i = 0; i < recipe.mInputs.length; i++) {
            if (recipe.mInputs[i] == null) continue;
            // Include catalysts (count zero), the representative, live ore ID and
            // explicit alternatives, even when those alternatives have unequal costs.
            variant(recipe.mInputs[i], recipe.isNBTSensitive);
            if (alt != null) {
                if (alt.mOreDictIds != null && i < alt.mOreDictIds.length && alt.mOreDictIds[i] >= 0)
                    post(new GTOreDictLookupIngredient(alt.mOreDictIds[i]));
                if (alt.mOreDictAlt != null && i < alt.mOreDictAlt.length && alt.mOreDictAlt[i] != null)
                    for (ItemStack stack : alt.mOreDictAlt[i]) variant(stack, recipe.isNBTSensitive);
            }
            slots++;
        }
        if (recipe.mFluidInputs != null) for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            boolean present = fluid(recipe.mFluidInputs[i]);
            if (recipe.mAltFluidInputs != null && i < recipe.mAltFluidInputs.length && recipe.mAltFluidInputs[i] != null)
                for (FluidStack stack : recipe.mAltFluidInputs[i]) present |= fluid(stack);
            if (present) slots++;
        }
        if (slots != first) rows.add(new Row(recipe, first, slots));
    }

    private boolean fluid(FluidStack stack) {
        if (stack == null || stack.getFluid() == null) return false;
        post(new GTFluidLookupIngredient(stack));
        return true;
    }

    @Override protected Stream<GTRecipe> lookupCandidateStream(ItemStack[] items, FluidStack[] fluids) {
        if (rows.isEmpty()) return Stream.empty();
        BitSet hit = new BitSet(slots);
        Consumer<GTRecipeLookupIngredient> accept = key -> {
            List<Integer> ids = postings.get(key);
            if (ids != null) for (int id : ids) hit.set(id);
        };
        for (ItemStack item : items) if (item != null) {
            GTItemStackLookupIngredient.fromRuntime(accept, item);
            GTItemDataLookupIngredient.fromRuntime(accept, item);
            GTOreDictLookupIngredient.fromRuntime(accept, item);
        }
        for (FluidStack fluid : fluids) if (fluid != null && fluid.getFluid() != null)
            GTFluidLookupIngredient.fromRuntime(accept, fluid);
        if (hit.isEmpty()) return Stream.empty();
        // One row per registered recipe, in registration order. Avoid scanning past
        // the end of a row in a dense BitSet (nextClearBit can cross many rows).
        return rows.stream().filter(row -> {
            for (int i = row.first; i < row.end; i++) if (!hit.get(i)) return false;
            return true;
        }).map(row -> row.recipe);
    }

    @Override public void clearRecipes() {
        super.clearRecipes();
        postings.clear();
        rows.clear();
        slots = 0;
    }

    // GT's private bulk rebuild bypasses compileRecipe and would recreate the tree.
    // getAllRecipes returns a snapshot on B. Preserve the original objects and categories.
    @Override public void removeRecipes(Collection<? extends GTRecipe> removed) {
        List<GTRecipe> keep = new ArrayList<>(getAllRecipes());
        keep.removeAll(removed);
        clearRecipes();
        for (GTRecipe recipe : keep) compileRecipe(recipe);
    }

    @Override public void reInit() {
        Collection<GTRecipe> recipes = getAllRecipes();
        clearRecipes();
        for (GTRecipe recipe : recipes) {
            reunify(recipe);
            compileRecipe(recipe);
        }
    }

    protected void reunify(GTRecipe recipe) {
        GTOreDictUnificator.setStackArray(true, true, recipe.mInputs);
        GTOreDictUnificator.setStackArray(true, true, recipe.mOutputs);
    }
}
