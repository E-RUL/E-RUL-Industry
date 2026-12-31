package com.erul.industry;

import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import com.glodblock.github.common.item.ItemFluidDrop;
import com.glodblock.github.common.item.ItemFluidEncodedPattern;
import com.glodblock.github.common.item.ItemFluidPacket;
import com.glodblock.github.loader.ItemAndBlockHolder;
import gregtech.api.recipe.RecipeMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;

/** An installed physical pattern, its own non-extractable selectors and private AE deliveries. */
final class JingweiPattern {
    private static final String PLAN_SELECTORS = "JWRecorded";
    final int slot;
    final ItemStack encoded;
    final JingweiMarkers tools = new JingweiMarkers(256);
    final JingweiMarkers recorded = new JingweiMarkers(256);
    final JingweiStock stock = new JingweiStock();
    ICraftingPatternDetails details;
    JingweiStock bill;
    static final int MAX_MULTIPLIER = 65536;
    int multiplier = 1, priority;
    boolean paused, refunding, automatic = true;
    long revision;
    String binding = "";
    private long epoch = Jingwei.recipeEpoch;
    private long generation = -1;
    private boolean manual;
    private final String hint;
    private final String requested;
    private PatternRoute preferred;
    final Map<String, PatternRoute> options = new LinkedHashMap<>();

    JingweiPattern(int slot, ItemStack stack) {
        this.slot = slot;
        encoded = stack.func_77946_l();
        encoded.field_77994_a = 1;
        NBTTagCompound tag = encoded.func_77978_p();
        String local = tag == null ? "" : tag.func_74779_i("erulJingweiMap");
        // A missing key means auto. GTNR treats an empty or ill-typed key as invalid.
        String poolKey = "gtnrPatternRecipeMap";
        requested = tag == null || !tag.func_74764_b(poolKey) ? null
            : tag.func_150297_b(poolKey, 8) ? tag.func_74779_i(poolKey) : "";
        hint = requested == null ? local : requested;
    }
    boolean active() { return !paused && !refunding && details != null && bill != null; }

    boolean decode(World world, int factor) {
        if (!(encoded.func_77973_b() instanceof ICraftingPatternItem) || factor < 1 || factor > MAX_MULTIPLIER
                || !stock.empty() && factor != multiplier) return false;
        ICraftingPatternItem decoder = (ICraftingPatternItem) encoded.func_77973_b();
        try {
            ItemStack copy = encoded.func_77946_l();
            JingweiMarkers selectors = new JingweiMarkers(recorded.capacity);
            // Old encoders may have truncated the original quantity to a signed byte even at 1x.
            NBTTagCompound tag = copy.func_77978_p();
            if (tag != null) {
                tag.func_82580_o(PLAN_SELECTORS);
                if (tag.func_150297_b("in", 9) && tag.func_150297_b("out", 9)
                        && (!scale(copy, "in", 1, selectors) || !scale(copy, "out", 1, null))) return false;
                // Both AE and AE2FC key a replayed plan by its encoded stack. Retain the distinction
                // between two molds with identical bills, without ever publishing a marker input.
                if (!selectors.empty()) tag.func_74782_a(PLAN_SELECTORS, selectors.save());
            }
            ItemStack scaledCopy = factor > 1 ? copy.func_77946_l() : null;
            ICraftingPatternDetails base = decoder.getPatternForItem(copy, world);
            if (base == null || base.isCraftable() || base.isInputOnly()) return false;
            JingweiStock input = JingweiStock.declared(base.getCondensedAEInputs());
            JingweiStock output = JingweiStock.declaredOutputs(base.getCondensedAEOutputs());
            if (input == null || output == null) return false;
            if (factor > 1) {
                // Ask AE to decode a scaled copy. Check both sides again for foreign encoders.
                if (!scale(scaledCopy, "in", factor, null) || !scale(scaledCopy, "out", factor, null)) return false;
                base = decoder.getPatternForItem(scaledCopy, world);
                if (base == null || base.isCraftable() || base.isInputOnly()) return false;
                JingweiStock scaled = JingweiStock.declared(base.getCondensedAEInputs());
                JingweiStock products = JingweiStock.declaredOutputs(base.getCondensedAEOutputs());
                if (scaled == null || products == null || !scaled.multipleOf(input, factor)
                        || !products.multipleOf(output, factor)) return false;
                input = scaled;
                output = products;
            }
            // A vanilla AE pattern can expose AE2FC packets as items. Publish native fluid stacks
            // to the crafting CPU and NAC, including after a serialized crafting plan is reloaded.
            if (wrappedFluids(base.getCondensedAEInputs()) || wrappedFluids(base.getCondensedAEOutputs())) {
                ItemStack nativePattern = new ItemStack(ItemAndBlockHolder.PATTERN);
                NBTTagCompound data = new NBTTagCompound();
                data.func_74782_a("in", input.networkEntries());
                data.func_74782_a("out", output.networkEntries());
                data.func_74757_a("beSubstitute", base.canBeSubstitute());
                if (!selectors.empty()) data.func_74782_a(PLAN_SELECTORS, selectors.save());
                if (!hint.isEmpty()) data.func_74778_a("erulJingweiMap", hint);
                nativePattern.func_77982_d(data);
                base = ItemAndBlockHolder.PATTERN.getPatternForItem(nativePattern, world);
                if (base == null || !input.multipleOf(JingweiStock.declared(base.getCondensedAEInputs()), 1)
                        || !output.multipleOf(JingweiStock.declaredOutputs(base.getCondensedAEOutputs()), 1)) return false;
            }
            base.setPriority(priority);
            recorded.items.clear();
            recorded.items.putAll(selectors.items);
            recorded.fluids.clear();
            recorded.fluids.putAll(selectors.fluids);
            details = base;
            bill = input;
            multiplier = factor;
            invalidate();
            return true;
        } catch (RuntimeException invalidEncoding) {
            return false;
        }
    }

    private static boolean wrappedFluids(IAEStack<?>[] entries) {
        for (IAEStack<?> entry : entries) {
            if (!(entry instanceof IAEItemStack)) continue;
            IAEItemStack item = (IAEItemStack) entry;
            if (item.getItem() instanceof ItemFluidPacket || item.getItem() instanceof ItemFluidDrop) return true;
        }
        return false;
    }

    private static boolean scale(ItemStack stack, String key, int factor, JingweiMarkers selectors) {
        if (stack.func_77978_p() == null) return false;
        NBTTagList list = stack.func_77978_p().func_150295_c(key, 10);
        for (int i = 0; i < list.func_74745_c(); i++) {
            NBTTagCompound entry = list.func_150305_b(i);
            if (entry.func_82582_d()) continue;
            if ("out".equals(key) && cpw.mods.fml.common.Loader.isModLoaded("thaumicenergistics")
                    && entry.func_74764_b("AspectTag")) {
                IAEStack<?> nativeStack = IAEStack.fromNBTGeneric(entry);
                if (nativeStack == null || EssentiaWorks.aspect(nativeStack) == null || nativeStack.getStackSize() <= 0)
                    return false;
                nativeStack.setStackSize(Math.multiplyExact(nativeStack.getStackSize(), factor)).writeToNBTGeneric(entry);
                continue;
            }
            if (entry.func_74764_b("FluidName")) {
                long amount = entry.func_74763_f("Cnt");
                if (amount <= 0) return false;
                entry.func_74772_a("Cnt", Math.multiplyExact(amount, factor));
                continue;
            }
            ItemStack item = ItemStack.func_77949_a(entry);
            if (item == null && (entry.func_74775_l("tag").func_74764_b("tenkeitechCatalystMarker")
                    || entry.func_74775_l("tag").func_74764_b("erulJingweiCatalystMarker"))) return false;
            if (item != null && item.func_77973_b() instanceof ItemFluidPacket) {
                // AE2FC stores one packet. The actual long quantity lives inside FluidStack.
                long n = Math.multiplyExact(ItemFluidPacket.getFluidAmount(item), factor);
                if (n <= 0) return false;
                ItemFluidPacket.setFluidAmount(item, n);
                entry.func_74782_a("tag", item.func_77978_p());
                entry.func_74768_a("Count", 1);
                entry.func_74772_a("Cnt", 1L);
            } else {
                // Platform reads int Count first. Legacy byte counts can wrap (3200 -> -128,
                // 257 -> 1) or saturate at 127. AE's Cnt retains the full quantity.
                long n = entry.func_74762_e("Count");
                long full = entry.func_74763_f("Cnt");
                if (n == 0 || entry.func_150297_b("Count", 1) && full > 127) n = full;
                if (n <= 0) return false;
                if (item != null && JingweiMarkers.carrier(item)) {
                    if (selectors == null || !selectors.record(item)) return false;
                    list.func_74744_a(i--);
                    continue;
                }
                n = Math.multiplyExact(n, factor);
                if (stack.func_77973_b() instanceof ItemFluidEncodedPattern) entry.func_74774_a("Count", (byte) 0);
                else entry.func_74768_a("Count", Math.toIntExact(n));
                entry.func_74772_a("Cnt", n);
            }
        }
        return list.func_74745_c() > 0;
    }

    void invalidate() {
        revision++;
        generation = -1;
        preferred = null;
        options.clear();
    }
    void configure() {
        binding = "";
        manual = false;
        invalidate();
    }
    void bind(PatternRoute chosen) {
        binding = chosen.key;
        manual = true;
        preferred = chosen;
        revision++;
    }
    boolean manual() { return manual; }
    boolean resolved() { return preferred != null; }
    boolean current(Jingwei ledger) {
        return generation == ledger.network.generation && epoch == Jingwei.recipeEpoch;
    }
    String category(Jingwei ledger) {
        if ("erulindustry.recipe.mega.nano".equals(hint)) return "@nac";
        if (slot >= ledger.capacity) return "@capacity";
        if (details == null) return "@invalid";
        if (ledger.known.isEmpty()) return "@offline";
        if (!current(ledger)) return "@identify";
        if (preferred != null) return preferred.map.unlocalizedName;
        if (!binding.isEmpty()) return "@expired";
        RecipeMap<?> only = null;
        for (PatternRoute candidate : options.values()) {
            if (only == null) only = candidate.map;
            else if (only != candidate.map) return "@choose";
        }
        return only == null ? "@unmatched" : only.unlocalizedName;
    }

    // Resolve the entire live union first. A caller's voltage, locks or polling order must
    // never break a tie between unrelated machines. Only an explicit selection stays pinned.
    String issue = "missing";
    void classify(Jingwei ledger) {
        if (current(ledger)) return;
        ledger.refreshPlans();
        resolve(ledger);
    }
    // Detached preview: do not invalidate advertisements or change the installed board.
    void resolve(Jingwei ledger) {
        options.clear();
        preferred = null;
        generation = ledger.network.generation;
        epoch = Jingwei.recipeEpoch;
        if (details == null || ledger.known.isEmpty() || "".equals(requested)
                || "erulindustry.recipe.mega.nano".equals(hint)) return;
        try {
            PatternRoute.Diagnosis diagnosis = new PatternRoute.Diagnosis();
            diagnosis.network = ledger.network;
            for (PatternRoute match : PatternRoute.find(ledger.network.maps(), details,
                    tools, recorded, ledger.common, ledger.shared, diagnosis)) {
                if (requested == null || requested.equals(match.map.unlocalizedName)) options.put(match.key, match);
            }
            issue = diagnosis.message();
        } catch (RuntimeException malformed) {
            issue = "check_failed";
            options.clear();
        }
        // A saved automatic route is a hint. Only an idle, unpinned board may
        // rediscover its one exact recipe after the server rebuilds its maps.
        // Never redirect an accepted delivery or a player's deliberate choice.
        boolean stale = !binding.isEmpty() && !options.containsKey(binding);
        boolean uniqueMagic = stale && options.size() == 1 && MagicWorks.school(options.values().iterator().next().map) >= 0;
        if (manual || !stock.empty() || stale && !uniqueMagic) {
            preferred = options.get(binding);
        } else {
            PatternRoute single = null;
            int hinted = 0;
            for (PatternRoute candidate : options.values()) {
                if (!candidate.map.unlocalizedName.equals(hint)) continue;
                single = candidate;
                hinted++;
            }
            if (hinted == 1) preferred = single;
            else if (options.size() == 1) preferred = options.values().iterator().next();
            binding = preferred == null ? "" : preferred.key;
        }
    }
    PatternRoute route(Jingwei ledger, RecipeMap<?>[] maps) {
        classify(ledger);
        if (preferred == null || !preferred.recipe.mEnabled || preferred.recipe.mFakeRecipe || maps == null) return null;
        for (RecipeMap<?> map : maps) if (map == preferred.map) return preferred;
        return null;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74768_a("Slot", slot);
        tag.func_74782_a("Pattern", encoded.func_77955_b(new NBTTagCompound()));
        tag.func_74768_a("Factor", multiplier);
        tag.func_74757_a("BatchOrder", automatic);
        tag.func_74768_a("Priority", priority);
        tag.func_74757_a("ManualRoute", manual);
        tag.func_74757_a("Paused", paused);
        tag.func_74757_a("Refund", refunding);
        tag.func_74778_a("Route", binding);
        tag.func_74782_a("Tools", tools.save());
        if (!stock.empty()) tag.func_74782_a("Stock", stock.save());
        return tag;
    }
    static JingweiPattern read(NBTTagCompound tag) {
        ItemStack item = ItemStack.func_77949_a(tag.func_74775_l("Pattern"));
        if (item == null) return null;
        JingweiPattern pattern = new JingweiPattern(tag.func_74762_e("Slot"), item);
        pattern.automatic = tag.func_74767_n("BatchOrder");
        pattern.multiplier = Math.max(1, tag.func_74762_e("Factor"));
        pattern.priority = tag.func_74762_e("Priority");
        pattern.paused = tag.func_74767_n("Paused");
        pattern.refunding = tag.func_74767_n("Refund");
        pattern.binding = tag.func_74779_i("Route");
        // Older saves did not distinguish a deliberate choice from an automatic one.
        pattern.manual = !pattern.binding.isEmpty()
            && (!tag.func_74764_b("ManualRoute") || tag.func_74767_n("ManualRoute"));
        pattern.tools.load(tag.func_74775_l("Tools"));
        pattern.stock.load(tag.func_74775_l("Stock"));
        return pattern;
    }
}
