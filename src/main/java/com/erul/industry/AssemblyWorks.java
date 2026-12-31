package com.erul.industry;

import static gregtech.api.util.GTRecipeConstants.COAL_CASING_TIER;
import static gregtech.api.util.GTRecipeConstants.PRECISE_ASSEMBLER_CASING_TIER;

import bartworks.API.enums.CircuitImprint;
import bartworks.API.recipe.BartWorksRecipeMaps;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchDataAccess;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackendPropertiesBuilder;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.maps.AssemblyLineFrontend;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.metaTileEntity.hatch.MTEHatchObjectHolder;

/** Artificer. The physical authorizations never become pretend consumables on an ME bill. */
final class AssemblyWorks {
    private static final Logger LOG = LogManager.getLogger("Erul/AssemblyWorks");
    private static final int PRECISION = 4; // preciseUnitCasing 3 + 1
    private static final int COMPONENT = 14; // highest component line casing 13 + 1

    // The GT backend and NEI keep the original recipe identity.
    private static final Map<GTRecipe, ItemStack> IMPRINTS = new IdentityHashMap<>();
    private static final RecipeMap<?> CAL = RecipeMapBuilder.of("erulindustry.recipe.works.cal", FeedBackend::new)
        .maxIO(6, 1, 1, 0).minInputs(1, 1).frontend(AssemblyCalFrontend::new)
        .neiHandlerInfo(b -> b.setDisplayStack(controller()))
        .build();
    private static final RecipeMap<?> LINE = RecipeMapBuilder.of("erulindustry.recipe.works.line", AssemblyLineBackend::new)
        .maxIO(16, 1, 4, 0).minInputs(1, 0).frontend(AssemblyLineFrontend::new)
        .neiRecipeBackgroundSize(170, 90).neiTransferRect(88, 8, 18, 72).neiTransferRect(124, 8, 18, 72)
        .neiHandlerInfo(b -> b.setDisplayStack(controller()))
        .neiSpecialInfoFormatter(info -> Collections.singletonList("研究后免科研棒，实耗原材料"))
        .build();
    private static final RecipeMap<?> BEC = RecipeMapBuilder.of("erulindustry.recipe.works.bec", FeedBackend::new)
        .maxIO(16, 1, 4, 0).minInputs(1, 1).frontend(AssemblyLineFrontend::new)
        .neiRecipeBackgroundSize(170, 90).neiTransferRect(88, 8, 18, 72).neiTransferRect(124, 8, 18, 72)
        .neiHandlerInfo(b -> b.setDisplayStack(controller()))
        .neiSpecialInfoFormatter(info -> AssemblyCondensate.description(info.recipe))
        .build();

    private static final RecipeMap<?>[] MAPS = {
        RecipeMaps.assemblerRecipes, GoodGeneratorRecipeMaps.preciseAssemblerRecipes,
        RecipeMaps.circuitAssemblerRecipes, CAL, GoodGeneratorRecipeMaps.componentAssemblyLineRecipes, LINE, BEC
    };
    private static final String[] NAMES = {
        "普通组装", "精密组装", "电路组装", "电路装配线", "部件装配线", "科研装配线", "凝聚态装配"
    };
    private static final int[] LEVELS = {1, 1, 1, 2, 3, 4, 5};
    private static boolean published;

    private AssemblyWorks() {}

    static class FeedBackend extends AssemblyIndexBackend {
        FeedBackend(RecipeMapBackendPropertiesBuilder builder) { super(builder); }

        @Override protected boolean filterFindRecipe(GTRecipe recipe, ItemStack[] items, FluidStack[] fluids,
                ItemStack special, boolean ignoreAmounts) {
            // GT sums by Fluid in maxParallel, but consumes by FluidStack.isFluidEqual. Never
            // count a tagged variant that the actual debit would leave untouched. Jingwei's
            // type-only query validates exact FluidIds separately in its bill.
            if (!ignoreAmounts) for (FluidStack need : recipe.mFluidInputs) {
                for (FluidStack input : fluids) {
                    if (input != null && input.amount > 0 && input.getFluid() == need.getFluid()
                            && !need.isFluidEqual(input)) return false;
                }
            }
            return super.filterFindRecipe(recipe, items, fluids, special, ignoreAmounts);
        }
    }

    private static ItemStack controller() {
        return GregTechAPI.METATILEENTITIES[MegaLayout.Kind.WORKS.id].getStackForm(1);
    }

    static List<Class<? extends IMetaTileEntity>> hatches() {
        return Arrays.<Class<? extends IMetaTileEntity>>asList(
            MTEHatchDataAccess.class, MTEHatchObjectHolder.class, MTEHatchNanite.class);
    }

    static RecipeMap<?>[] maps() { return MAPS.clone(); }

    static String title(RecipeMap<?> map) {
        for (int i = 0; i < MAPS.length; i++) if (map == MAPS[i]) return NAMES[i];
        return null;
    }

    static int rank(RecipeMap<?> map) {
        for (int i = 0; i < MAPS.length; i++) if (map == MAPS[i]) return LEVELS[i];
        return 5;
    }

    // A few loaders (and CutCorners) are still running at our FMLLoadCompleteEvent.
    // Hold source identities only until the common second END tick, never a per-tick scan.
    private static final class Imports {
        final Map<GTRecipe, GTRecipe> circuits = new IdentityHashMap<>();
        final Map<RecipeAssemblyLine, GTRecipe> lines = new IdentityHashMap<>();
        final Map<GTRecipe, GTRecipe> condensates = new IdentityHashMap<>();
    }

    private static Imports pending;

    static synchronized void publish() {
        if (published) return;
        pending = new Imports();
        refresh(false);
        published = true;
    }

    /** Called once by MegaStages before rebuilding the directory and invalidating NEI and ME. */
    static synchronized void lateRefresh() {
        if (pending == null) return;
        refresh(true);
        pending = null;
    }

    private static void refresh(boolean late) {
        Collection<GTRecipe> circuits = BartWorksRecipeMaps.circuitAssemblyLineRecipes.getAllRecipes();
        Collection<GTRecipe> condensates = TecTechRecipeMaps.condensateAssemblingRecipes.getAllRecipes();
        reconcile(CAL, circuits, pending.circuits, AssemblyWorks::circuit, "CAL", r -> r.getOutput(0));
        reconcile(LINE, RecipeAssemblyLine.sAssemblylineRecipes, pending.lines, AssemblyLineBackend::compile,
            "assembly line", r -> r.mOutput);
        reconcile(BEC, condensates, pending.condensates, (r, old) -> active(r)
            ? AssemblyCondensate.convert(r, old) : null, "condensate assembly", r -> r.getOutput(0));
        LOG.info("Precision Assembly CAL {}/{}, researched lines {}/{}, condensate {}/{} [{}; GT complete={}]",
            CAL.getAllRecipes().size(), circuits.size(), LINE.getAllRecipes().size(),
            RecipeAssemblyLine.sAssemblylineRecipes.size(), BEC.getAllRecipes().size(), condensates.size(),
            late ? "settled" : "initial", GregTechAPI.sFullLoadFinished);
    }

    // Compare by source identity, not by output. Different research or imprints may produce
    // identical stacks. Only add new/changed rows, retiring deleted or disabled rows as a batch.
    private static <T> void reconcile(RecipeMap<?> map, Collection<T> sources, Map<T, GTRecipe> imported,
            BiFunction<T, GTRecipe, GTRecipe> convert, String kind, Function<T, ItemStack> output) {
        Map<T, GTRecipe> before = new IdentityHashMap<>(imported);
        imported.clear();
        List<GTRecipe> retired = new ArrayList<>();
        for (T source : sources) {
            if (source == null || imported.containsKey(source)) continue;
            boolean failedBefore = before.containsKey(source) && before.get(source) == null;
            GTRecipe old = before.remove(source);
            GTRecipe row = null;
            try {
                row = convert.apply(source, old);
            } catch (IllegalArgumentException | ArithmeticException invalid) {
                if (!failedBefore) LOG.warn("Cannot import {} {}: {}", kind, output.apply(source), invalid.getMessage());
            }
            imported.put(source, row);
            if (row == old) continue;
            if (old != null) retired.add(old);
            if (row != null) {
                row.setRecipeCategory(map.getDefaultRecipeCategory());
                map.getBackend().compileRecipe(row);
            }
        }
        for (GTRecipe stale : before.values()) if (stale != null) retired.add(stale);
        if (!retired.isEmpty()) {
            map.getBackend().removeRecipes(retired);
            if (map == CAL) for (GTRecipe stale : retired) IMPRINTS.remove(stale);
        }
    }

    private static GTRecipe circuit(GTRecipe source, GTRecipe previous) {
        if (!active(source)) return null;
        if (!(source.mSpecialItems instanceof ItemStack)) throw new IllegalArgumentException("missing CAL imprint");
        // GTNH Core uses get(0) for display. Validate the original CAL row before clearing the imprint.
        ItemStack sample = ((ItemStack) source.mSpecialItems).func_77946_l();
        sample.field_77994_a = 1;
        if (CircuitImprint.findCircuitImprintByImprintStack(sample) == null) {
            throw new IllegalArgumentException("unrecognized CAL imprint " + sample);
        }
        if (previous != null && ItemStack.func_77989_b(IMPRINTS.get(previous), sample)
                && sameFeed(previous, source, source.mFluidInputs)) return previous;
        // The GT NEI special slot would become an ingredient even at count zero.
        GTRecipe cal = source.copy();
        cal.mSpecialItems = null;
        IMPRINTS.put(cal, sample);
        return cal;
    }

    static boolean sameFeed(GTRecipe row, GTRecipe source, FluidStack[] fluids) {
        if (row.mSpecialValue != source.mSpecialValue || row.isNBTSensitive != source.isNBTSensitive
                || !Arrays.equals(row.mInputChances, source.mInputChances)
                || !Arrays.equals(row.mOutputChances, source.mOutputChances)
                || !sameItems(row.mInputs, source.mInputs) || !sameItems(row.mOutputs, source.mOutputs)
                || !sameFluids(row.mFluidInputs, fluids)) return false;
        row.mDuration = source.mDuration;
        row.mEUt = source.mEUt;
        return true;
    }

    private static boolean sameItems(ItemStack[] a, ItemStack[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (!ItemStack.func_77989_b(a[i], b[i])) return false;
        return true;
    }

    static boolean sameFluids(FluidStack[] a, FluidStack[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) {
            if (!a[i].isFluidEqual(b[i]) || a[i].amount != b[i].amount) return false;
        }
        return true;
    }

    static boolean active(GTRecipe recipe) {
        return recipe != null && recipe.mEnabled && !recipe.mFakeRecipe && recipe.mDuration > 0 && recipe.mEUt > 0;
    }

    static FactoryCharge prepare(MegaIndustry m, RecipeMap<?> map, GTRecipe recipe) {
        if (m == null || !active(recipe) || recipe.getRecipeCategory() == null
                || recipe.getRecipeCategory().recipeMap != map) return FactoryCharge.blocked("无效装配工艺");
        if (map == MAPS[0] || map == MAPS[2]) return FactoryCharge.NONE;
        if (map == MAPS[1]) {
            int need = Math.max(recipe.mSpecialValue, recipe.getMetadataOrDefault(PRECISE_ASSEMBLER_CASING_TIER, 0));
            return need > PRECISION ? FactoryCharge.blocked("精密单元等级不足") : FactoryCharge.NONE;
        }
        if (map == MAPS[4]) {
            int need = Math.max(recipe.mSpecialValue, recipe.getMetadataOrDefault(COAL_CASING_TIER, 0));
            return need > COMPONENT ? FactoryCharge.blocked("部件装配等级不足") : FactoryCharge.NONE;
        }
        if (map == CAL && IMPRINTS.containsKey(recipe)) return FactoryCharge.NONE;
        if (map == LINE && AssemblyLineBackend.source(recipe) != null) return FactoryCharge.NONE;
        if (map == BEC) return AssemblyCondensate.prepare(m, recipe);
        return FactoryCharge.blocked("装配工艺不匹配");
    }

    static boolean selectable(RecipeMap<?> map) { return map == CAL || map == LINE || map != null && "erulindustry.recipe.magic.thaum_arcane".equals(map.unlocalizedName); }

    static FactoryCharge gate(String reason, IntSupplier capacity) {
        return new FactoryCharge() {
            @Override public int available(int limit) {
                if (limit <= 0) return 0;
                try {
                    return Math.max(0, Math.min(limit, capacity.getAsInt()));
                } catch (RuntimeException staleHatch) {
                    return 0;
                }
            }
            @Override public boolean commit(int count) { return count > 0 && available(count) == count; }
            @Override public void rollback() {} // no consumables outside the GT or ME transaction
            @Override public String reason() { return reason; }
        };
    }
}
