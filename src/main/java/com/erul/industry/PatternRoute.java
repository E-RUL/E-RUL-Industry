package com.erul.industry;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEStack;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeItemInput;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** A processing pattern resolved against one GT recipe. All amounts below are for ONE GT operation. */
public final class PatternRoute {
    public final RecipeMap<?> map;
    public final GTRecipe recipe;
    public final String key;
    public final int copies;
    public final ItemStack[] items, supplyItems, tools;
    public final FluidStack[] fluids, supplyFluids, fluidTools;
    final boolean usesCommon;

    private PatternRoute(RecipeMap<?> map, GTRecipe recipe, int copies, Bill paid, Bill shared, Bill virtual,
                         boolean usesCommon) {
        this.map = map;
        this.recipe = recipe;
        this.copies = copies;
        items = paid.items();
        fluids = paid.fluids();
        supplyItems = shared.items();
        supplyFluids = shared.fluids();
        tools = virtual.items();
        fluidTools = virtual.fluids();
        this.usesCommon = usesCommon;
        key = RecipeIdentity.key(map, recipe);
    }

    /** Search GT's existing ingredient indices only on a change of pattern, recipe map or configuration. */
    public static List<PatternRoute> find(RecipeMap<?>[] supported, ICraftingPatternDetails pattern,
            ItemStack[] ghosts, FluidStack[] phantomFluids, ItemStack[] sharedItems, FluidStack[] sharedFluids) {
        Bill tools = new Bill();
        tools.mark(ghosts, phantomFluids);
        Bill supply = new Bill();
        supply.mark(sharedItems, sharedFluids);
        return find(supported, pattern, tools, new Bill(), supply);
    }

    static List<PatternRoute> find(RecipeMap<?> map, ICraftingPatternDetails pattern, JingweiMarkers manual,
            JingweiMarkers recorded, JingweiMarkers common, JingweiMarkers shared) {
        return find(new RecipeMap<?>[]{map}, pattern, manual, recorded, common, shared);
    }

    static List<PatternRoute> find(RecipeMap<?>[] maps, ICraftingPatternDetails pattern, JingweiMarkers manual,
            JingweiMarkers recorded, JingweiMarkers common, JingweiMarkers shared) {
        Bill tools = new Bill();
        tools.mark(manual.items(), manual.fluids());
        tools.mark(recorded.items(), recorded.fluids());
        Bill optional = new Bill();
        optional.mark(common.items(), common.fluids());
        Bill supply = new Bill();
        supply.mark(shared.items(), shared.fluids());
        return find(maps, pattern, tools, optional, supply);
    }

    private static List<PatternRoute> find(RecipeMap<?>[] supported, ICraftingPatternDetails pattern,
            Bill tools, Bill common, Bill supply) {
        if (supported == null || pattern == null || pattern.isCraftable() || pattern.isInputOnly()) {
            return Collections.emptyList();
        }
        Bill incoming = Bill.declared(pattern.getCondensedAEInputs(), false);
        Bill outgoing = Bill.declared(pattern.getCondensedAEOutputs(), true);
        if (incoming == null || outgoing == null) return Collections.emptyList();
        // These detached type probes are only used by GT's read-only index lookup. They never
        // enter a hatch. In particular the payable ledger below contains no virtual quantities.
        // Keep two slots when GT counts a consumed and a zero-cost input of the same type
        // towards a map's minimum item/fluid count. Deduplicate within each group only.
        ItemStack[] itemTypes = Stream.concat(
                Stream.concat(incoming.item.keySet().stream(), supply.item.keySet().stream()).distinct(),
                Stream.concat(tools.item.keySet().stream(), common.item.keySet().stream()).distinct())
            .map(id -> id.getItemStack((int) Math.min(Integer.MAX_VALUE, incoming.item.getOrDefault(id, 1L))))
            .toArray(ItemStack[]::new);
        FluidStack[] fluidTypes = Stream.concat(
                Stream.concat(incoming.fluid.keySet().stream(), supply.fluid.keySet().stream()).distinct(),
                Stream.concat(tools.fluid.keySet().stream(), common.fluid.keySet().stream()).distinct())
            .map(id -> id.getFluidStack((int) Math.min(Integer.MAX_VALUE, incoming.fluid.getOrDefault(id, 1L))))
            .toArray(FluidStack[]::new);
        Map<String, PatternRoute> matches = new LinkedHashMap<>();
        for (RecipeMap<?> map : supported) {
            if (map == null) continue;
            try {
                Stream<GTRecipe> rows;
                if (EssentiaWorks.handles(map)) {
                    if (incoming.item.size() != 1 || !incoming.fluid.isEmpty()) continue;
                    rows = EssentiaWorks.recipes(incoming.items());
                } else if (BioProcesses.vat(map)) rows = map.getAllRecipes().stream();
                else if (BioProcesses.lab(map)) rows = Stream.concat(map.getAllRecipes().stream(),
                    BioProcesses.patternRows(itemTypes, outgoing.items()));
                else rows = map.findRecipeQuery().items(itemTypes).fluids(fluidTypes).dontCheckStackSizes(true)
                    .caching(false).findAll();
                rows.distinct().forEach(recipe -> {
                        PatternRoute route = match(map, recipe, incoming, outgoing, tools, common, supply);
                        if (route != null) matches.putIfAbsent(route.key, route);
                    });
            } catch (RuntimeException unsupported) {
                // A special backend must neither suppress other stages nor leave partial results.
                matches.values().removeIf(route -> route.map == map);
            }
        }
        return new ArrayList<>(matches.values());
    }

    private static PatternRoute match(RecipeMap<?> map, GTRecipe recipe, Bill incoming, Bill outgoing,
                                      Bill markers, Bill common, Bill allowed) {
        if (!recipe.mEnabled || recipe.mFakeRecipe || recipe.mDuration <= 0) return null;
        int copies = outgoing.multipleOf(recipe);
        if (copies <= 0) return null;
        Bill paid = incoming.perOperation(copies);
        if (paid == null) return null;
        Bill left = paid.perOperation(1);
        Bill shared = new Bill();
        Bill tools = new Bill();
        for (int i = 0; i < recipe.mInputs.length; i++) {
            ItemStack raw = recipe.mInputs[i];
            if (raw == null) continue;
            // The order ledger is exact. A random consumption roll cannot be charged as a fixed bill.
            if (raw.field_77994_a > 0) {
                if (recipe.getInputChance(i) < 10000) return null;
                continue;
            }
            if (raw.field_77994_a < 0) return null;
            if (BioProcesses.needsPhysicalTemplate(recipe, raw)) continue;
            ItemId tool = ItemId.create(raw);
            if (!markers.item.containsKey(tool) && !common.item.containsKey(tool)) return null;
            if (!JingweiMarkers.reusable(raw)) return null;
            tools.item.put(tool, 0L);
        }
        // GT merges identical slots and retains ore dictionary / NBT matching rules. A stack
        // with a positive size must be paid even when a marker of the same type is present.
        for (RecipeItemInput need : recipe.getCachedCombinedItemInputs()) {
            if (need.inputAmount == 0) continue;
            if (need.inputAmount < 0 || need.inputAmount > Integer.MAX_VALUE) return null;
            if (left.takeItem(need)) continue;
            ItemId source = allowed.itemSource(need, 0L);
            if (source == null || paid.item.containsKey(source)) return null;
            shared.item.merge(source, need.inputAmount, Math::addExact);
        }
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            FluidStack raw = recipe.mFluidInputs[i];
            if (raw == null) continue;
            if (raw.amount < 0) return null;
            if (raw.amount == 0) {
                FluidId tool = FluidId.create(raw);
                if (!markers.fluid.containsKey(tool) && !common.fluid.containsKey(tool)) return null;
                tools.fluid.put(tool, 0L);
                continue;
            }
            if (recipe.getFluidInputChance(i) < 10000) return null;
            FluidStack[] alternatives = recipe.mAltFluidInputs != null && i < recipe.mAltFluidInputs.length
                ? recipe.mAltFluidInputs[i] : null;
            FluidStack supplied = left.fluidSource(raw, alternatives, true);
            if (supplied != null) {
                Bill.subtract(left.fluid, FluidId.create(supplied), supplied.amount);
                continue;
            }
            FluidStack source = allowed.fluidSource(raw, alternatives, false);
            if (source == null || paid.fluid.containsKey(FluidId.create(source))) return null;
            shared.fluid.merge(FluidId.create(source), (long) source.amount, Math::addExact);
        }
        if (!left.empty() || !shared.fitsStacks()) return null;
        // Per-pattern selectors identify this route. The common pool may contain tools for unrelated patterns.
        if (!tools.item.keySet().containsAll(markers.item.keySet())
                || !tools.fluid.keySet().containsAll(markers.fluid.keySet())) {
            return null;
        }
        boolean usesCommon = tools.item.size() > markers.item.size() || tools.fluid.size() > markers.fluid.size();
        return new PatternRoute(map, recipe, copies, paid, shared, tools, usesCommon);
    }

    /** Quantities are kept separate from the identity. AE patterns can contain more than 2^31 units. */
    private static final class Bill {
        final Map<ItemId, Long> item = new LinkedHashMap<>();
        final Map<FluidId, Long> fluid = new LinkedHashMap<>();
        final Map<String, Long> aspect = new LinkedHashMap<>();

        static Bill declared(IAEStack<?>[] stacks, boolean output) {
            // Decode fluid packets the same way as pushPattern. Only selectors may be zero.
            JingweiStock stock = output ? JingweiStock.declaredOutputs(stacks) : JingweiStock.declared(stacks);
            if (stock == null) return null;
            Bill bill = new Bill();
            bill.item.putAll(stock.items);
            bill.fluid.putAll(stock.fluids);
            bill.aspect.putAll(stock.aspects);
            return bill;
        }

        void mark(ItemStack[] items, FluidStack[] fluids) {
            if (items != null) for (ItemStack stack : items) {
                if (stack != null && stack.func_77973_b() != null) item.put(ItemId.create(stack), 0L);
            }
            if (fluids != null) for (FluidStack stack : fluids) {
                if (stack != null && stack.getFluid() != null) fluid.put(FluidId.create(stack), 0L);
            }
        }

        boolean empty() { return item.isEmpty() && fluid.isEmpty(); }

        int multipleOf(GTRecipe recipe) {
            Bill products = new Bill();
            if (recipe instanceof EssentiaWorks.Smelt)
                ((EssentiaWorks.Smelt) recipe).aspects.forEach((tag, amount) -> products.aspect.put(tag, (long) amount));
            for (int i = 0; i < recipe.mOutputs.length; i++) {
                ItemStack output = recipe.mOutputs[i];
                if (output == null || output.field_77994_a <= 0) continue;
                long rolls = recipe.getOutputChance(i) / 10000;
                if (rolls > 0) products.item.merge(ItemId.create(output), rolls * output.field_77994_a, Math::addExact);
            }
            for (int i = 0; i < recipe.mFluidOutputs.length; i++) {
                FluidStack output = recipe.mFluidOutputs[i];
                if (output == null || output.amount <= 0) continue;
                long rolls = recipe.getFluidOutputChance(i) / 10000;
                if (rolls > 0) products.fluid.merge(FluidId.create(output), rolls * output.amount, Math::addExact);
            }
            if (item.size() != products.item.size() || fluid.size() != products.fluid.size()
                    || aspect.size() != products.aspect.size()) return 0;
            int factor = ratio(item, products.item, -1);
            if (factor != 0) factor = ratio(fluid, products.fluid, factor);
            return factor == 0 ? 0 : ratio(aspect, products.aspect, factor);
        }

        private static <T> int ratio(Map<T, Long> total, Map<T, Long> unit, int factor) {
            for (Map.Entry<T, Long> entry : unit.entrySet()) {
                long amount = total.getOrDefault(entry.getKey(), 0L);
                long each = entry.getValue();
                if (amount == 0 || amount % each != 0 || amount / each > Integer.MAX_VALUE) return 0;
                if (factor == -1) factor = (int) (amount / each);
                if (factor != amount / each) return 0;
            }
            return factor;
        }

        Bill perOperation(int copies) {
            Bill unit = new Bill();
            for (Map.Entry<ItemId, Long> entry : item.entrySet()) {
                if (entry.getValue() % copies != 0) return null;
                unit.item.put(entry.getKey(), entry.getValue() / copies);
            }
            for (Map.Entry<FluidId, Long> entry : fluid.entrySet()) {
                if (entry.getValue() % copies != 0) return null;
                unit.fluid.put(entry.getKey(), entry.getValue() / copies);
            }
            return unit.fitsStacks() ? unit : null;
        }

        boolean fitsStacks() {
            for (long n : item.values()) if (n > Integer.MAX_VALUE) return false;
            for (long n : fluid.values()) if (n > Integer.MAX_VALUE) return false;
            return true;
        }

        private static <T> void subtract(Map<T, Long> totals, T key, long amount) {
            long rest = totals.get(key) - amount;
            if (rest == 0) totals.remove(key);
            else totals.put(key, rest);
        }

        boolean takeItem(RecipeItemInput need) {
            ItemId source = itemSource(need, need.inputAmount);
            if (source == null) return false;
            subtract(item, source, need.inputAmount);
            return true;
        }

        ItemId itemSource(RecipeItemInput need, long quantity) {
            for (Map.Entry<ItemId, Long> entry : item.entrySet()) {
                if (entry.getValue() < quantity) continue;
                ItemStack stack = entry.getKey().getItemStack();
                if (need.matchesRecipe(GTOreDictUnificator.getAssociation(stack), stack)) return entry.getKey();
            }
            return null;
        }

        FluidStack fluidSource(FluidStack raw, FluidStack[] choices, boolean requireAmount) {
            if (choices == null) choices = new FluidStack[]{raw};
            for (FluidStack choice : choices) {
                if (choice == null || choice.amount <= 0) continue;
                long stored = fluid.getOrDefault(FluidId.create(choice), -1L);
                if (stored >= (requireAmount ? choice.amount : 0)) return choice;
            }
            return null;
        }

        ItemStack[] items() {
            ItemStack[] result = new ItemStack[item.size()];
            int index = 0;
            for (Map.Entry<ItemId, Long> entry : item.entrySet()) {
                result[index++] = entry.getKey().getItemStack(entry.getValue().intValue());
            }
            return result;
        }

        FluidStack[] fluids() {
            FluidStack[] result = new FluidStack[fluid.size()];
            int index = 0;
            for (Map.Entry<FluidId, Long> entry : fluid.entrySet()) {
                result[index++] = entry.getKey().getFluidStack(entry.getValue().intValue());
            }
            return result;
        }
    }
}
