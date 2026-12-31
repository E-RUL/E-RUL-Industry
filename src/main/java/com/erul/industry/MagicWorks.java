package com.erul.industry;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackendPropertiesBuilder;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.recipe.metadata.IRecipeMetadataStorage;
import gregtech.api.recipe.metadata.SimpleRecipeMetadataKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

/** Registration, provider boundary and routing for the Arcana industrial matrix. */
final class MagicWorks {
    private static final String[] MODS = {"Thaumcraft", "AWWayofTime", "Botania", "witchery"};
    private static final String[] PREFIX = {"thaum_", "blood_", "botany_", "witch_"};
    private static final String[] TROPHY = {"Akashic_Record", "Orb_Armok", "pool", "infinityegg"};
    static final String[] LICENSE = {"阿卡西记录", "阿蒙克气血宝珠", "永恒魔力池", "无限之蛋"};
    private static final Map<RecipeMap<?>, MagicWorks> STAGES = new LinkedHashMap<>();
    static final RecipeMetadataKey<MagicCost.Price> PRICE =
        SimpleRecipeMetadataKey.create(MagicCost.Price.class, "erulindustry.magic.price");
    private static final ItemStack[] HATCH = new ItemStack[4];
    private static boolean published;
    private final int school;
    private final String title;

    private MagicWorks(int school, String title) {
        this.school = school;
        this.title = title;
    }

    static boolean loaded(int school) {
        return school >= 0 && school < MODS.length && Loader.isModLoaded(MODS[school]);
    }

    static ItemStack trophy(int school) {
        if (!loaded(school)) return null;
        String mod = school < 2 ? "Avaritia" : MODS[school];
        if (!Loader.isModLoaded(mod)) return null;
        Item item = GameRegistry.findItem(mod, TROPHY[school]);
        return item == null ? null : new ItemStack(item, 1, school == 2 ? 1 : 0);
    }

    /** The flower is a distinct alternative, never a wildcard for other specialFlower subtypes. */
    static ItemStack flowerTrophy() {
        if (!loaded(2) || !Loader.isModLoaded("Avaritia")) return null;
        Item flower = GameRegistry.findItem("Botania", "specialFlower");
        if (flower == null) return null;
        ItemStack sample = MagicSources.Pool.flower();
        return sample != null && sample.func_77973_b() == flower && sample.field_77994_a == 1
            && sample.func_77960_j() == 0 && sample.func_77978_p() != null
            && sample.func_77978_p().func_150297_b("type", 8)
            && !sample.func_77978_p().func_74764_b("tenkeitechCatalystMarker")
            && !sample.func_77978_p().func_74764_b("erulJingweiCatalystMarker")
            && "asgardandelion".equals(sample.func_77978_p().func_74779_i("type")) ? sample : null;
    }

    static void register() {
        for (int id = 31922; id <= 31925; id++) {
            if (GregTechAPI.METATILEENTITIES[id] != null) throw new IllegalStateException("Occupied hatch " + id);
        }
        HATCH[0] = new AspectHatch().getStackForm(1);
        for (int i = 1; i < 3; i++) HATCH[i] = new MagicHatch(i).getStackForm(1);
        HATCH[3] = new MagicPsiHatch().getStackForm(1);
        if (loaded(0)) MagicThaum.register();
        if (loaded(1)) MagicBlood.register();
        if (loaded(2)) MagicBotany.register();
        if (loaded(3)) MagicWitch.register();
    }

    static List<Class<? extends IMetaTileEntity>> hatches() {
        return Arrays.asList(MagicHatch.class, MagicPsiHatch.class);
    }

    static void recipes() {
        ItemList[] parts = {ItemList.Emitter_UEV, ItemList.Electric_Pump_UEV,
            ItemList.Conveyor_Module_UEV};
        for (int i = 0; i < parts.length; i++) {
            ItemStack base = ItemList.Hull_UEV.get(1);
            if (GTValues.RA.stdBuilder().itemInputs(base, ItemList.Sensor_UEV.get(2),
                    parts[i].get(2), ItemList.Circuit_Bioprocessor.get(4), GTUtility.getIntegratedCircuit(19 + i))
                    .fluidInputs(Materials.SolderingAlloy.getMolten(1152))
                    .itemOutputs(HATCH[i].func_77946_l()).duration(400).eut(TierEU.RECIPE_UEV)
                    .addTo(RecipeMaps.assemblerRecipes).isEmpty()) {
                throw new IllegalStateException("Rejected magic hatch " + i);
            }
        }
    }

    static void publish() {
        if (published) return;
        if (loaded(0)) MagicThaum.publish();
        if (loaded(1)) MagicBlood.publish();
        if (loaded(2)) MagicBotany.publish();
        if (loaded(3)) MagicWitch.publish();
        published = true;
    }

    static RecipeMap<?> stage(int school, String id, String title) {
        if (published || !loaded(school) || !id.startsWith(PREFIX[school])
                || !id.matches("[a-z0-9_]+") || title.trim().isEmpty()) throw new IllegalArgumentException(id);
        // One posting per input choice, never a tree of cross-slot combinations.
        RecipeMap<?> map = RecipeMapBuilder.of("erulindustry.recipe.magic." + id, MagicIndex::new)
            .maxIO(16, 16, 4, 4).minInputs(0, 0).frontend(MagicFrontend::new)
            .neiRecipeBackgroundSize(186, 102).neiRecipeBackgroundOffset(5, 11)
            .neiHandlerInfo(b -> b.setDisplayStack(GregTechAPI.METATILEENTITIES[31920].getStackForm(1))
                .setShowOverlayButton(true).setMaxRecipesPerPage(1).setWidth(186).setHeight(198).setWindowWidth(220))
            .unificateOutputNEI(false).build();
        STAGES.put(map, new MagicWorks(school, title));
        return map;
    }

    static RecipeMap<?>[] maps() {
        return STAGES.keySet().stream().filter(m -> !published || EssentiaWorks.handles(m) || !m.getAllRecipes().isEmpty())
            .toArray(RecipeMap<?>[]::new);
    }

    static String title(RecipeMap<?> map) {
        MagicWorks stage = STAGES.get(map);
        return stage == null ? "" : stage.title;
    }

    static int school(RecipeMap<?> map) {
        MagicWorks stage = STAGES.get(map);
        return stage == null ? -1 : stage.school;
    }

    /** Keep GT's real builder output including alternatives, exact NBT, chances and zero-sized tools. */
    static boolean add(RecipeMap<?> map, GTRecipeBuilder builder, MagicCost cost) {
        return add(map,builder,cost,false);
    }

    static boolean add(RecipeMap<?> map, GTRecipeBuilder builder, MagicCost cost, boolean grouped) {
        if (published || !STAGES.containsKey(map) || builder == null || cost == null
                || builder.getDuration() <= 0 || builder.getEUt() <= 0) return false;
        builder.metadata(PRICE, cost.freeze(builder.getDuration()));
        GTRecipe r = builder.getItemInputsOreDict() != null || builder.getFluidInputsInterchangeable() != null
            ? builder.buildWithAlt().orElse(null) : builder.build().orElse(null);
        if (r == null || !r.mEnabled || r.mHidden || r.mFakeRecipe || r.mSpecialItems != null
                || r.mInputs.length > 16 || r.mOutputs.length > 16
                || r.mFluidInputs.length > 4 || r.mFluidOutputs.length > 4
                || r.mOutputs.length + r.mFluidOutputs.length == 0
                || r.getRecipeCategory() != null && r.getRecipeCategory() != map.getDefaultRecipeCategory()) return false;
        boolean consumes = false;
        for (ItemStack item : r.mInputs) {
            if (item == null || item.func_77973_b() == null || item.field_77994_a < 0) return false;
            consumes |= item.field_77994_a > 0;
        }
        for (FluidStack fluid : r.mFluidInputs) {
            if (fluid == null || fluid.getFluid() == null || fluid.amount < 0) return false;
            consumes |= fluid.amount > 0;
        }
        for (ItemStack item : r.mOutputs) {
            if (item == null || item.func_77973_b() == null || item.field_77994_a <= 0) return false;
            for (ItemStack tool : r.mInputs) {
                if (tool.field_77994_a == 0 && tool.func_77969_a(item) && ItemStack.func_77970_a(tool, item)) return false;
            }
        }
        for (FluidStack fluid : r.mFluidOutputs) {
            if (fluid == null || fluid.getFluid() == null || fluid.amount <= 0) return false;
        }
        if (!consumes) return false;
        if (r instanceof GTRecipe_WithAlt) r = ExplicitRecipe.checked((GTRecipe_WithAlt) r);
        if (r == null) return false;
        if (grouped) {
            // The table has already assigned selectors to indistinguishable bills. GT's
            // checkCollision ignores stack sizes and also accepts a proper subset. Only
            // reject an identical row here, never a different operation on the same salt.
            java.util.stream.Stream<GTRecipe> hits = map.findRecipeQuery().items(r.mInputs).fluids(r.mFluidInputs)
                .dontCheckStackSizes(true).caching(false).findAll();
            String identity = RecipeIdentity.key(map, r);
            if (hits.anyMatch(old -> identity.equals(RecipeIdentity.key(map,old)))) return false;
        } else if (map.findRecipeQuery().items(r.mInputs).fluids(r.mFluidInputs).checkCollision()) return false;
        return map.add(r) != null;
    }

    private static final class MagicIndex extends AssemblyIndexBackend {
        MagicIndex(RecipeMapBackendPropertiesBuilder builder) { super(builder); }

        @Override protected void reunify(GTRecipe recipe) {
            // Keep explicit samples and their representative in sync with the validated bill.
            if (!(recipe instanceof ExplicitRecipe)) super.reunify(recipe);
        }

        @Override protected boolean filterFindRecipe(GTRecipe recipe, ItemStack[] items, FluidStack[] fluids,
                ItemStack special, boolean ignoreAmounts) {
            // GT counts by Fluid but consumes by isFluidEqual. Jingwei checks exact FluidIds separately.
            if (!ignoreAmounts) for (FluidStack required : recipe.mFluidInputs) {
                for (FluidStack input : fluids) {
                    if (input != null && input.amount > 0 && input.getFluid() == required.getFluid()
                            && !required.isFluidEqual(input)) return false;
                }
            }
            return super.filterFindRecipe(recipe, items, fluids, special, ignoreAmounts);
        }
    }

    /** B's GTRecipe_WithAlt ignores explicit lists without an ore ID when compiling its bill.
     * Keep the public GT/NEI lists and real ore IDs intact. Only the private costs use synthetic
     * keys to select GT's exact alternative matcher, shared by manual debit and PatternRoute. */
    private static final class ExplicitRecipe extends GTRecipe_WithAlt {
        private final IRecipeMetadataStorage metadata;
        private RecipeItemInput[] bill;
        private boolean hasOre;

        private ExplicitRecipe(GTRecipe_WithAlt r) {
            // The public legacy constructor unifies stacks in place and has no metadata argument.
            super(false, null, null, null, null, null, null, null, null, null,
                r.mDuration, r.mEUt, r.mSpecialValue, null, r.mAltFluidInputs);
            metadata = r.getMetadataStorage();
            mInputs = new ItemStack[r.mInputs.length];
            mOreDictAlt = new ItemStack[mInputs.length][];
            mOreDictIds = r.mOreDictIds == null ? null : r.mOreDictIds.clone();
            mOutputs = r.mOutputs;
            mFluidInputs = r.mFluidInputs;
            mFluidOutputs = r.mFluidOutputs;
            mInputChances = r.mInputChances;
            mOutputChances = r.mOutputChances;
            mFluidInputChances = r.mFluidInputChances;
            mFluidOutputChances = r.mFluidOutputChances;
            mCanBeBuffered = r.mCanBeBuffered;
            mNeedsEmptyOutput = r.mNeedsEmptyOutput;
            isNBTSensitive = true;
            setNeiDesc(r.getNeiDesc());
            setRecipeCategory(r.getRecipeCategory());
        }

        private static int ore(GTRecipe_WithAlt r, int i) {
            return r.mOreDictIds != null && i < r.mOreDictIds.length ? r.mOreDictIds[i] : -1;
        }

        static GTRecipe checked(GTRecipe_WithAlt r) {
            if (r.mOreDictAlt != null) for (int i = 0; i < r.mInputs.length && i < r.mOreDictAlt.length; i++) {
                if (ore(r, i) < 0 && r.mOreDictAlt[i] != null && r.mOreDictAlt[i].length > 1) {
                    ExplicitRecipe row = new ExplicitRecipe(r);
                    return row.compile(r) ? row : null;
                }
            }
            return r;
        }

        private boolean compile(GTRecipe_WithAlt r) {
            Map<List<?>, RecipeItemInput> groups = new LinkedHashMap<>();
            Set<GTUtility.ItemId> used = new HashSet<>();
            for (int i = 0; i < mInputs.length; i++) {
                ItemStack main = r.mInputs[i];
                int amount = main.field_77994_a, id = ore(r, i);
                hasOre |= id >= 0;
                ItemStack[] choices = i < r.mOreDictAlt.length ? r.mOreDictAlt[i] : null;
                if (choices == null || choices.length == 0) choices = new ItemStack[]{main};
                ItemStack[] samples = mOreDictAlt[i] = new ItemStack[choices.length];
                Set<GTUtility.ItemId> types = new HashSet<>();
                for (int j = 0; j < choices.length; j++) {
                    ItemStack s = choices[j];
                    if (s == null || s.func_77973_b() == null || s.field_77994_a != amount
                            || s.func_77960_j() == OreDictionary.WILDCARD_VALUE) return false;
                    if (amount == 0) for (ItemStack out : mOutputs) {
                        if (GTUtility.areStacksEqual(s, out, false)) return false;
                    }
                    samples[j] = s.func_77946_l();
                    types.add(GTUtility.ItemId.create(samples[j]));
                }
                if (!types.contains(GTUtility.ItemId.create(main))) return false;
                mInputs[i] = main.func_77946_l();
                List<?> group = Arrays.asList(id, types);
                RecipeItemInput cost = groups.get(group);
                if (cost == null) {
                    // A partial intersection could spend the same stack twice in GT's parallel estimate.
                    for (GTUtility.ItemId type : types) if (!used.add(type)) return false;
                    cost = new RecipeItemInput(id >= 0 ? id : Integer.MAX_VALUE - i,
                        mInputs[i], 0, true, samples);
                    groups.put(group, cost);
                } else if ((cost.inputAmount == 0) != (amount == 0)) return false;
                cost.inputAmount += amount;
                cost.chanceWeightedAmount += (double) amount * getInputChance(i) / 10000;
            }
            bill = groups.values().toArray(new RecipeItemInput[0]);
            return true;
        }

        @Override protected RecipeItemInput[] buildItemInputCache() { return bill; }

        @Override public double maxParallelCalculatedByInputs(int limit, FluidStack[] fluids, ItemStack... items) {
            if (items != null) for (ItemStack stack : items) if (stack != null) {
                if (stack.func_77960_j() == OreDictionary.WILDCARD_VALUE) return 0;
                // New live ore registrations must not let two different groups claim the same stack.
                if (hasOre) {
                    boolean matched = false;
                    for (RecipeItemInput cost : bill) if (cost.matchesType(stack)) {
                        if (matched) return 0;
                        matched = true;
                    }
                }
            }
            return super.maxParallelCalculatedByInputs(limit, fluids, items);
        }

        @Override public IRecipeMetadataStorage getMetadataStorage() { return metadata; }
        @Override public <T> T getMetadata(RecipeMetadataKey<T> key) { return key.cast(metadata.getMetadata(key)); }
        @Override public <T> T getMetadataOrDefault(RecipeMetadataKey<T> key, T fallback) {
            return key.cast(metadata.getMetadataOrDefault(key, fallback));
        }
    }

    static FactoryCharge prepare(MegaIndustry m, RecipeMap<?> map, GTRecipe recipe) {
        if (EssentiaWorks.handles(map) && recipe instanceof EssentiaWorks.Smelt) return FactoryCharge.NONE;
        if (m == null || school(map) < 0 || recipe == null || !recipe.mEnabled || recipe.mFakeRecipe
                || recipe.getRecipeCategory() != map.getDefaultRecipeCategory()
                || recipe.getMetadata(PRICE) == null) return FactoryCharge.blocked("魔法工艺无效");
        return MagicCharge.prepare(m, map, recipe.getMetadata(PRICE));
    }
}
