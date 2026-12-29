package com.erul.industry;

import static gregtech.api.util.GTRecipeConstants.*;

import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchBulkCatalystHousing;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTUtility;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.nbthandlers.MTEHatchCatalysts;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** The catalyst is a real hatch requirement, never an AE input or an encoded virtual marker. */
final class MegaChemistry {
    static final RecipeMap<?> PLANT = table("plant");
    static final RecipeMap<?> QUANTUM = table("quantum");
    private static final Map<GTRecipe, Source> SOURCE = new IdentityHashMap<>();

    private static RecipeMap<?> table(String key) {
        return RecipeMapBuilder.of("erulindustry.recipe.mega." + key)
            .maxIO(16, 16, 8, 8).minInputs(0, 0).frontend(MegaProcessFrontend::new)
            .progressBarPos(83, 43).progressBarSize(20, 16).logoPos(84, 86)
            .neiRecipeBackgroundSize(186, 120)
            .unificateOutputNEI(false).build();
    }

    static void publish() {
        for (GTRecipe r : RecipeMaps.chemicalPlantRecipes.getAllRecipes()) add(r, PLANT);
        for (GTRecipe r : RecipeMaps.quantumForceTransformerRecipes.getAllRecipes()) add(r, QUANTUM);
    }

    // GT's NEI cache retains the compiled recipe by identity. Keep the hatch sample out of every GT input slot.
    private static final class Source {
        final GTRecipe recipe;
        final ItemStack tool;

        Source(GTRecipe recipe, ItemStack catalyst) {
            this.recipe = recipe;
            tool = catalyst == null ? null : catalyst.func_77946_l();
            if (tool != null) tool.field_77994_a = 1;
        }
    }

    static GTRecipe original(GTRecipe recipe) {
        Source source = SOURCE.get(recipe);
        return source == null ? recipe : source.recipe;
    }

    static ItemStack catalyst(GTRecipe recipe) {
        Source source = SOURCE.get(recipe);
        return source == null || source.tool == null ? null : source.tool.func_77946_l();
    }

    // CachedDefaultRecipe reads alternatives before mInputs. Keep GT's matcher and NEI on the same indices.
    private static void compactAlternatives(GTRecipe_WithAlt copy, int[] kept, int size) {
        if (copy.mOreDictAlt != null) {
            ItemStack[][] variants = new ItemStack[size][];
            for (int i = 0; i < size; i++) {
                if (kept[i] < copy.mOreDictAlt.length) variants[i] = copy.mOreDictAlt[kept[i]];
            }
            copy.mOreDictAlt = variants;
        }
        if (copy.mOreDictIds != null) {
            int[] ids = new int[size];
            for (int i = 0; i < size; i++)
                ids[i] = kept[i] < copy.mOreDictIds.length ? copy.mOreDictIds[kept[i]] : -1;
            copy.mOreDictIds = ids;
        }
    }

    private static int[] chances(int n, int chance) {
        int[] array = new int[n];
        Arrays.fill(array, chance);
        return array;
    }

    private static void add(GTRecipe r, RecipeMap<?> map) {
        if (!r.mEnabled || r.mFakeRecipe || r.mHidden || r.mEUt <= 0 || r.mDuration <= 0) return;
        int n = r.mOutputs.length + r.mFluidOutputs.length;
        if (n == 0 || r.mOutputs.length > 16 || r.mFluidInputs.length > 8 || r.mFluidOutputs.length > 8) return;
        GTRecipe copy = r.copy();
        if (r.mAltFluidInputs != null) {
            copy.mAltFluidInputs = r.mAltFluidInputs.clone();
            for (int i = 0; i < copy.mAltFluidInputs.length; i++) {
                if (copy.mAltFluidInputs[i] != null) copy.mAltFluidInputs[i] = copy.mAltFluidInputs[i].clone();
            }
        }
        ItemStack catalyst = null;
        boolean charged = false;
        if (map == QUANTUM) {
            catalyst = r.getMetadata(QFT_CATALYST);
            if (catalyst == null || r.mSpecialValue > 4) return;
            copy.setOutputChances(chances(r.mOutputs.length, 10000));
            copy.setFluidOutputChances(chances(r.mFluidOutputs.length, 10000));
        } else {
            if (Math.max(r.mSpecialValue, r.getMetadataOrDefault(CHEMPLANT_CASING_TIER, 0)) > 7) return;
            List<ItemStack> ordinary = new ArrayList<>();
            int[] inputChances = new int[r.mInputs.length];
            int[] kept = new int[r.mInputs.length];
            for (int i = 0; i < r.mInputs.length; i++) {
                ItemStack input = r.mInputs[i];
                if (input == null) continue;
                if (input.field_77994_a == 0 && MTEChemicalPlant.isCatalyst(input)) {
                    if (catalyst != null && !GTUtility.areStacksEqual(catalyst, input, true)) return;
                    catalyst = input;
                    continue;
                }
                kept[ordinary.size()] = i;
                inputChances[ordinary.size()] = r.getInputChance(i);
                ordinary.add(input.func_77946_l());
            }
            if (ordinary.size() != r.mInputs.length) {
                copy.setInputs(ordinary.toArray(new ItemStack[0]));
                copy.mInputChances = r.mInputChances == null ? null : Arrays.copyOf(inputChances, ordinary.size());
                if (copy instanceof GTRecipe_WithAlt) compactAlternatives((GTRecipe_WithAlt) copy, kept, ordinary.size());
            }
        }
        if (copy.mInputs.length > 16) return;
        for (ItemStack s : copy.mInputs) if (s != null && s.field_77994_a > 0) charged = true;
        for (FluidStack f : copy.mFluidInputs) if (f != null && f.amount > 0) charged = true;
        if (!charged) return;
        copy.mSpecialItems = null;
        copy.setRecipeCategory(map.getDefaultRecipeCategory());
        SOURCE.put(map.getBackend().compileRecipe(copy), new Source(r, catalyst));
    }

    private static boolean free(MegaIndustry machine, ItemStack need, MegaJob current) {
        long stock = 0;
        for (MTEHatch hatch : machine.auxiliaries) {
            if (!(hatch instanceof MTEHatchBulkCatalystHousing) || !hatch.isValid()) continue;
            MTEHatchBulkCatalystHousing bus = (MTEHatchBulkCatalystHousing) hatch;
            if (bus.getItemStack() != null && bus.getStoredCatalystMeta() == need.func_77960_j()
                    && GTUtility.areStacksEqual(need, bus.getItemStack(), true)) stock += Math.max(0, bus.getItemCount());
        }
        for (MegaJob job : machine.jobs) {
            if (job == current) break;
            if (!job.completed() && job.tool != null && GTUtility.areStacksEqual(need, job.tool, true)) stock--;
        }
        return stock > 0;
    }

    static boolean reserved(MegaIndustry machine, MegaJob job) {
        return free(machine, job.tool, job);
    }

    static FactoryCharge prepare(MegaIndustry m, RecipeMap<?> map, GTRecipe recipe) {
        if (map != PLANT && map != QUANTUM) return FactoryCharge.NONE;
        Source source = SOURCE.get(recipe);
        if (source == null) return FactoryCharge.blocked("缺少化工配方依据");
        final ItemStack need = source.tool;
        if (need == null)
            return map == PLANT ? FactoryCharge.NONE : FactoryCharge.blocked("缺少量子催化剂信息");
        return new FactoryCharge() {
            public int available(int limit) {
                for (MTEHatch h : m.auxiliaries) {
                    if (!h.isValid()) continue;
                    if (map == PLANT && h instanceof MTEHatchCatalysts) {
                        for (ItemStack slot : ((MTEHatchCatalysts) h).getContentUsageSlots()) {
                            if (slot != null && slot.field_77994_a > 0 && GTUtility.areStacksEqual(need, slot, true)) return limit;
                        }
                    }
                }
                if (map == PLANT) return 0;
                return free(m, need, null) ? limit : 0;
            }
            public boolean commit(int count) { return count > 0 && available(count) == count; }
            public void rollback() {}
            public String reason() { return (map == PLANT ? "催化剂仓需 " : "大宗催化剂仓需 ") + need.func_82833_r(); }
        };
    }
}
