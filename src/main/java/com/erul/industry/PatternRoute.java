package com.erul.industry;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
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
    // A GT working view, never passed to stock.available/debit or ME withdrawal.
    final ItemStack[] nativeItems;
    final boolean usesCommon;
    final int selector;

    private PatternRoute(RecipeMap<?> map, GTRecipe recipe, int copies, Bill paid, Bill shared, Bill virtual,
                         boolean usesCommon, int selector, List<ItemStack> slots) {
        this.selector = selector;
        this.map = map;
        this.recipe = recipe;
        this.copies = copies;
        items = paid.items();
        fluids = paid.fluids();
        supplyItems = shared.items();
        if (slots != null) nativeItems = slots.toArray(new ItemStack[0]);
        else if (supplyItems.length == 0) nativeItems = items;
        else {
            nativeItems = java.util.Arrays.copyOf(items, items.length + supplyItems.length);
            System.arraycopy(supplyItems, 0, nativeItems, items.length, supplyItems.length);
        }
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
        return find(supported, pattern, tools, new Bill(), supply, null);
    }

    static List<PatternRoute> find(RecipeMap<?> map, ICraftingPatternDetails pattern, JingweiMarkers manual,
            JingweiMarkers recorded, JingweiMarkers common, JingweiMarkers shared) {
        return find(new RecipeMap<?>[]{map}, pattern, manual, recorded, common, shared);
    }

    static List<PatternRoute> find(RecipeMap<?>[] maps, ICraftingPatternDetails pattern, JingweiMarkers manual,
            JingweiMarkers recorded, JingweiMarkers common, JingweiMarkers shared) {
        return find(maps, pattern, manual, recorded, common, shared, null);
    }
    static final class Diagnosis {
        JingweiNetwork network;
        boolean indexed, product, unsupported;
        String message() {
            return product ? "wrong_bill" : indexed ? "wrong_product" : unsupported ? "check_failed" : "missing";
        }
    }
    static List<PatternRoute> find(RecipeMap<?>[] maps, ICraftingPatternDetails pattern, JingweiMarkers manual,
            JingweiMarkers recorded, JingweiMarkers common, JingweiMarkers shared, Diagnosis diagnosis) {
        Bill tools = new Bill();
        tools.mark(manual.items(), manual.fluids());
        tools.mark(recorded.items(), recorded.fluids());
        Bill optional = new Bill();
        optional.mark(common.items(), common.fluids());
        Bill supply = new Bill();
        supply.mark(shared.items(), shared.fluids());
        return find(maps, pattern, tools, optional, supply, diagnosis);
    }

    private static List<PatternRoute> find(RecipeMap<?>[] supported, ICraftingPatternDetails pattern,
            Bill tools, Bill common, Bill supply, Diagnosis diagnosis) {
        if (supported == null || pattern == null || pattern.isCraftable() || pattern.isInputOnly()) {
            return Collections.emptyList();
        }
        Bill incoming = Bill.declared(pattern.getCondensedAEInputs(), false);
        Bill outgoing = Bill.declared(pattern.getCondensedAEOutputs(), true);
        if (incoming == null || outgoing == null) return Collections.emptyList();
        // These detached type probes are only used by GT's read-only index lookup. They never
        // enter a hatch. In particular the payable ledger below contains no virtual quantities.
        // Keep paid and zero-cost probes separate. Expand repeated paid slots below.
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
        ItemStack[] probes = originalSlots(pattern, incoming, itemTypes);
        int markers = tools.item.size();
        for (ItemId id : common.item.keySet()) if (!tools.item.containsKey(id)) markers++;
        Map<String, PatternRoute> matches = new LinkedHashMap<>();
        for (RecipeMap<?> map : supported) {
            if (map == null) continue;
            try {
                Stream<GTRecipe> rows;
                int required = 0;
                if (EssentiaWorks.handles(map)) {
                    if (incoming.item.size() != 1 || !incoming.fluid.isEmpty()) continue;
                    rows = EssentiaWorks.recipes(incoming.items());
                } else if (BioProcesses.vat(map)) rows = map.getAllRecipes().stream();
                else if (BioProcesses.lab(map)) rows = Stream.concat(map.getAllRecipes().stream(),
                    BioProcesses.patternRows(itemTypes, outgoing.items()));
                else {
                    int min = map.getBackend().getProperties().minItemInputs;
                    if (min > itemTypes.length) required = min; // a split probe alone cannot authorize a row
                    ItemStack[] query = probes.length >= min ? probes : splitProbe(probes, min, probes.length - markers, incoming);
                    rows = map.findRecipeQuery().items(query).fluids(fluidTypes).dontCheckStackSizes(true)
                        .caching(false).findAll();
                }
                final int minimum = required;
                rows.distinct().forEach(recipe -> {
                        if (diagnosis != null) {
                            diagnosis.indexed = true;
                            if (!diagnosis.product) diagnosis.product = outgoing.multipleOf(recipe) > 0;
                        }
                        PatternRoute route = match(map, recipe, incoming, outgoing, tools, common, supply,
                            diagnosis == null ? null : diagnosis.network);
                        if (route != null && route.nativeItems.length + route.tools.length >= minimum)
                            matches.putIfAbsent(route.key, route);
                    });
            } catch (RuntimeException unsupported) {
                if (diagnosis != null) diagnosis.unsupported = true;
                // A special backend must neither suppress other stages nor leave partial results.
                matches.values().removeIf(route -> route.map == map);
            }
        }
        return new ArrayList<>(matches.values());
    }

    // Uncondensed AE slots are a hint for GT's index, never a second source of funds.
    // A fluid wrapper, a stale snapshot or an optional provider may omit part of the view.
    private static ItemStack[] originalSlots(ICraftingPatternDetails pattern, Bill incoming, ItemStack[] types) {
        if (incoming.item.isEmpty()) return types;
        try {
            IAEStack<?>[] raw = pattern.getAEInputs();
            if (raw == null || raw.length <= incoming.item.size()) return types;
            List<ItemStack> slots = new ArrayList<>();
            Map<ItemId, Long> left = new LinkedHashMap<>(incoming.item);
            for (IAEStack<?> entry : raw) {
                if (!(entry instanceof IAEItemStack)) continue;
                ItemId id = ItemId.create(((IAEItemStack) entry).getItemStack());
                if (!incoming.item.containsKey(id)) continue;
                long n = entry.getStackSize();
                if (n < 1 || n > Integer.MAX_VALUE || n > left.getOrDefault(id, 0L)) return types;
                Bill.subtract(left, id, n);
                slots.add(id.getItemStack((int) n));
            }
            if (!left.isEmpty() || slots.size() <= incoming.item.size()) return types;
            // itemTypes starts with the condensed paid items, then supplies and tool probes.
            for (int i = incoming.item.size(); i < types.length; i++) slots.add(types[i]);
            return slots.toArray(new ItemStack[0]);
        } catch (RuntimeException | AbstractMethodError unsupported) { return types; }
    }

    // GT checks non-null slots before checking ingredient totals, even in size-blind mode.
    // Split only up to that minimum. Never split tool probes, or create a paid unit.
    private static ItemStack[] splitProbe(ItemStack[] types, int min, int positives, Bill incoming) {
        List<ItemStack> slots = new ArrayList<>(java.util.Arrays.asList(types));
        for (int i = 0; i < positives && slots.size() < min; i++) {
            ItemStack stack = types[i];
            int amount = stack.field_77994_a;
            if (amount < 2 || !incoming.item.containsKey(ItemId.create(stack))) continue;
            int parts = Math.min(amount, min - slots.size() + 1);
            for (int k = 0; k < parts; k++) {
                ItemStack copy = stack.func_77946_l();
                copy.field_77994_a = amount / parts + (k < amount % parts ? 1 : 0);
                if (k == 0) slots.set(i, copy); else slots.add(copy);
            }
        }
        // ME supplies have no declared quantity. They are type probes only. The matched
        // recipe sets the amount and the order must reserve it before a native invocation.
        for (int i = 0; i < positives && slots.size() < min; i++) {
            if (!incoming.item.containsKey(ItemId.create(types[i]))) {
                while (slots.size() < min) slots.add(types[i].func_77946_l());
            }
        }
        return slots.toArray(new ItemStack[0]);
    }

    /** An ordinary ME slot supplies an active bill, never a choice of process.
     * Keep shared inputs out of the delivered count even when they have the same item ID. */
    static final class Active {
        private final Bill paid, products;
        private final Bill visible = new Bill(), delivered = new Bill(), supply = new Bill();

        Active(ICraftingPatternDetails details, ItemStack[] local, FluidStack[] liquids, ItemStack[] common,
                boolean circuit) {
            paid = Bill.declared(details.getCondensedAEInputs(), false);
            products = Bill.declared(details.getCondensedAEOutputs(), true);
            visible.mark(local, liquids);
            visible.mark(common, null);
            supply.mark(common, null);
            for (ItemStack item : local) if (item != null && item.field_77994_a > 0)
                delivered.item.merge(ItemId.create(item), (long)item.field_77994_a, Math::addExact);
            if (liquids != null) for (FluidStack f : liquids) if (f != null && f.amount > 0)
                delivered.fluid.merge(FluidId.create(f), (long)f.amount, Math::addExact);
            // GTNR exposes ordered and distinct shared types together. Its API gives precedence
            // to delivered types. Never replace a missing ordered item with a shared one.
            if (circuit && paid != null) {
                for (ItemId key : delivered.item.keySet()) if (!paid.item.containsKey(key)) supply.item.put(key, 0L);
                for (FluidId key : delivered.fluid.keySet()) if (!paid.fluid.containsKey(key)) supply.fluid.put(key, 0L);
            }
        }

        PatternRoute route(RecipeMap<?> map, GTRecipe row) {
            if (paid == null || products == null) return null;
            return match(map, row, paid, products, new Bill(), visible, supply);
        }

        int limit(PatternRoute route) {
            long n = Integer.MAX_VALUE;
            for (ItemStack item : route.items)
                n = Math.min(n, delivered.item.getOrDefault(ItemId.create(item),0L) / item.field_77994_a);
            for (FluidStack fluid : route.fluids)
                n = Math.min(n, delivered.fluid.getOrDefault(FluidId.create(fluid),0L) / fluid.amount);
            return (int)n;
        }
    }

    private static PatternRoute match(RecipeMap<?> map, GTRecipe recipe, Bill incoming, Bill outgoing,
                                      Bill markers, Bill common, Bill allowed) {
        return match(map, recipe, incoming, outgoing, markers, common, allowed, null);
    }

    private static PatternRoute match(RecipeMap<?> map, GTRecipe recipe, Bill incoming, Bill outgoing,
                                      Bill markers, Bill common, Bill allowed, JingweiNetwork network) {
        if (!recipe.mEnabled || recipe.mFakeRecipe || recipe.mDuration <= 0) return null;
        int copies = outgoing.multipleOf(recipe);
        if (copies <= 0) return null;
        Bill paid = incoming.perOperation(copies);
        if (paid == null) return null;
        Bill left = paid.perOperation(1);
        Bill shared = new Bill();
        Bill tools = new Bill();
        int positiveSlots = 0;
        for (int i = 0; i < recipe.mInputs.length; i++) {
            ItemStack raw = recipe.mInputs[i];
            if (raw == null) continue;
            // The order ledger is exact. A random consumption roll cannot be charged as a fixed bill.
            if (raw.field_77994_a > 0) {
                if (recipe.getInputChance(i) < 10000) return null;
                positiveSlots++;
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
        // Preserve the original working order and avoid extra copies on ordinary recipes.
        RecipeItemInput[] needs = recipe.getCachedCombinedItemInputs();
        int groups = 0;
        for (RecipeItemInput need : needs) if (need.inputAmount > 0) groups++;
        List<ItemStack> slots = positiveSlots > groups ? new ArrayList<>(positiveSlots) : null;
        for (RecipeItemInput need : needs) {
            if (need.inputAmount == 0) continue;
            if (need.inputAmount < 0 || need.inputAmount > Integer.MAX_VALUE) return null;
            ItemId source = left.itemSource(need, need.inputAmount);
            if (source != null) Bill.subtract(left.item, source, need.inputAmount);
            else {
                source = allowed.itemSource(need, 0L);
                if (source == null || paid.item.containsKey(source)) return null;
                shared.item.merge(source, need.inputAmount, Math::addExact);
            }
            if (slots != null) appendSlots(slots, recipe, need, source);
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
        int selector = JingweiPools.DIRECT;
        for (ItemId id : markers.item.keySet()) if (!tools.item.containsKey(id)) {
            // Only the routing circuit may be additional to the recipe. It must belong
            // to a real endpoint, and a regular machine cannot consume this order.
            if (network == null || selector >= 0) return null;
            selector = JingweiPools.routingNumber(id.getItemStack());
            if (selector < 0) return null;
        }
        if (!tools.fluid.keySet().containsAll(markers.fluid.keySet())) return null;
        boolean usesCommon = tools.item.size() + (selector >= 0 ? 1 : 0) > markers.item.size()
            || tools.fluid.size() > markers.fluid.size();
        PatternRoute route = new PatternRoute(map, recipe, copies, paid, shared, tools, usesCommon, selector, slots);
        return network == null || network.supports(route) ? route : null;
    }

    // Rebuild the recipe's positive slots using the actual matched source (including NBT).
    // Custom recipes can supply synthetic costs. Only expand a group with an exact raw sum.
    private static void appendSlots(List<ItemStack> slots, GTRecipe row, RecipeItemInput need, ItemId source) {
        int start = slots.size();
        long total = 0;
        for (ItemStack raw : row.mInputs) {
            if (raw == null || raw.field_77994_a <= 0 || !need.matchesType(raw)) continue;
            total += raw.field_77994_a;
            slots.add(source.getItemStack(raw.field_77994_a));
        }
        if (total != need.inputAmount) {
            slots.subList(start, slots.size()).clear();
            slots.add(source.getItemStack((int) need.inputAmount));
        }
    }

    // The normal GT index cannot find some rows until their selector is present.
    // Only the selected unresolved board gets this explanation. Require an exact
    // paid bill and outputs with the proposed tools before showing any names.
    static String missingTools(Jingwei master, JingweiPattern board) {
        Bill paid = Bill.declared(board.details.getCondensedAEInputs(),false);
        Bill product = Bill.declared(board.details.getCondensedAEOutputs(),true);
        if (paid == null || product == null) return "";
        Bill selectors = new Bill(), common = new Bill(), supply = new Bill();
        selectors.mark(board.recorded.items(),board.recorded.fluids());
        selectors.mark(board.tools.items(),board.tools.fluids());
        common.mark(master.common.items(),master.common.fluids());
        supply.mark(master.shared.items(),master.shared.fluids());
        for (RecipeMap<?> map : master.network.maps()) try {
            if (EssentiaWorks.handles(map)) continue;
            for (GTRecipe row : map.getAllRecipes()) {
                boolean relevant = false;
                for (ItemStack out : row.mOutputs)
                    if (out != null && matchesProduct(product,out)) { relevant = true; break; }
                if (!relevant && !product.fluid.isEmpty()) for (FluidStack out : row.mFluidOutputs)
                    if (out != null && product.fluid.containsKey(FluidId.create(out))) { relevant = true; break; }
                if (!relevant) continue;
                Bill extras = new Bill();
                extras.item.putAll(common.item);
                extras.fluid.putAll(common.fluid);
                List<String> missing = new ArrayList<>();
                for (ItemStack raw : row.mInputs) if (raw != null && raw.field_77994_a == 0
                        && !BioProcesses.needsPhysicalTemplate(row,raw)) {
                    ItemId id = ItemId.create(raw);
                    if (!selectors.item.containsKey(id) && extras.item.put(id,0L) == null) missing.add(raw.func_82833_r());
                }
                for (FluidStack raw : row.mFluidInputs) if (raw != null && raw.amount == 0) {
                    FluidId id = FluidId.create(raw);
                    if (!selectors.fluid.containsKey(id) && extras.fluid.put(id,0L) == null) missing.add(raw.getLocalizedName());
                }
                if (!missing.isEmpty() && match(map,row,paid,product,selectors,extras,supply) != null)
                    return String.join(" / ",missing);
            }
        } catch (RuntimeException unsupported) { /* A dynamic backend may expose only an index. */ }
        return "";
    }
    private static boolean matchesProduct(Bill product, ItemStack out) {
        for (ItemId id : product.item.keySet()) if (id.getItemStack(1).func_77969_a(out)) return true;
        return false;
    }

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
