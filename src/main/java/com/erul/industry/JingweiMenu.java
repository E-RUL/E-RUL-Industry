package com.erul.industry;

import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import com.glodblock.github.common.item.ItemFluidPacket;
import gregtech.api.recipe.RecipeMap;
import appeng.api.config.Actionable;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

/** Per-player selection, clipboard and search. Only player inventory slots participate in vanilla transfer. */
final class JingweiMenu extends Container {
    static final int PAGE = 40, BOARD = 5;
    final ArrayBlockingQueue<NBTTagCompound> edits = new ArrayBlockingQueue<>(32);
    private final EntityPlayer player;
    private final JingweiHatch hatch;
    private final Jingwei ledger;
    private final Set<JingweiPattern> marked = new LinkedHashSet<>();
    private final List<JingweiPattern> filtered = new ArrayList<>();
    static final int PRIVATE = 0, COMMON = 1, RECORDED = 2;
    private static final AtomicLong WINDOWS = new AtomicLong();
    private final long session = WINDOWS.incrementAndGet();
    // Netty only enqueues. Tokens describe the actual object shown, not its output or slot number.
    private final Object[] visible = new Object[PAGE];
    private final long[] tokens = new long[PAGE];
    private final int[] positions = new int[PAGE];
    private long sequence, nonce, layout, selection;
    private int patternPage, scope;
    private boolean closed;
    private JingweiPattern focus;
    private String query = "", note = "";
    private int tab, page, ticks, choice = -1;
    private String group;
    private boolean browsing;
    private JingweiPattern follow;
    private final java.util.Map<String, Integer> categories = new java.util.LinkedHashMap<>();
    private long rendered = -1;
    private NBTTagCompound clipboard, previous;
    private boolean refresh = true;

    JingweiMenu(EntityPlayer player, JingweiHatch hatch) {
        this.player = player;
        this.hatch = hatch;
        ledger = player.field_70170_p.field_72995_K ? null : hatch.master();
        for (int row = 0; row < 4; row++) for (int col = 0; col < 9; col++) {
            func_75146_a(new Slot(player.field_71071_by, row == 3 ? col : 9 + row * 9 + col,
                14 + 18 * col, 146 + row * 18 + (row == 3 ? 4 : 0)));
        }
    }
    long nextSequence() { return ++sequence; }

    @Override public void func_75134_a(EntityPlayer p) {
        closed = true;
        edits.clear();
        super.func_75134_a(p);
    }
    @Override public boolean func_75145_c(EntityPlayer p) {
        if (p != player) return false;
        if (p.field_70170_p.field_72995_K) return true;
        return !closed && ledger != null && hatch.access(p) && hatch.master() == ledger
            && hatch.getBaseMetaTileEntity().func_70300_a(p);
    }
    private void select(JingweiPattern next) {
        if (focus == next) return;
        focus = next;
        choice = -1;
        selection++;
    }
    private void clearMarks() {
        if (!marked.isEmpty()) {
            marked.clear();
            selection++;
        }
    }
    private void reveal(JingweiPattern pattern) {
        pattern.classify(ledger);
        follow = pattern;
        query = "";
        tab = 0;
        moveTo(pattern);
        select(pattern);
        refresh = true;
    }
    private void moveTo(JingweiPattern pattern) {
        browsing = true;
        group = pattern.category(ledger);
        clearMarks();
        int index = 0;
        for (JingweiPattern p : ledger.slots.headMap(pattern.slot, false).values()) if (matches(p)) index++;
        patternPage = index / PAGE;
        if (tab == 0) page = patternPage;
        layout++;
    }
    private JingweiPattern transfer(int index) {
        if (tab == BOARD) return null;
        Slot source = func_75139_a(index);
        ItemStack stack = source.func_75211_c();
        if (stack == null || !source.func_82869_a(player)) return null;
        JingweiPattern last = null;
        while (stack.field_77994_a > 0) {
            JingweiPattern placed = ledger.installAt(stack, -1);
            if (placed == null) break;
            last = placed;
        }
        if (last != null) {
            if (stack.field_77994_a == 0) source.func_75215_d(null);
            else source.func_75218_e();
            source.func_82870_a(player, stack);
        }
        return last;
    }
    @Override public ItemStack func_82846_b(EntityPlayer p, int index) {
        if (ledger == null || index < 0 || index >= 36 || p.field_71070_bA != this || !func_75145_c(p)) return null;
        note = "";
        JingweiPattern placed = transfer(index);
        if (placed != null) reveal(placed);
        else if (func_75139_a(index).func_75216_d()) note = ledger.slots.size() >= ledger.capacity ? "no_space" : "insert_only";
        refresh = true;
        // Both sides return null (no client prediction and no vanilla recursive transfer).
        // Send the authoritative slot BEFORE NetHandlerPlayServer suppresses normal updates
        // during the accepted C0E transaction and advances the container's slot cache.
        EntityPlayerMP owner = (EntityPlayerMP) player;
        owner.func_71111_a(this, index, func_75139_a(index).func_75211_c());
        owner.func_71113_k();
        return null;
    }
    @Override public void func_75142_b() {
        if (ledger != null && !closed && player.field_71070_bA == this && !ledger.locked
                && !((EntityPlayerMP) player).field_71137_h && func_75145_c(player)) {
            ledger.network.validate();
            process((EntityPlayerMP) player);
        }
        // Includes all physical edits made by the menu in this tick.
        super.func_75142_b();
    }
    private void process(EntityPlayerMP owner) {
        for (int i = 0; i < 8; i++) {
            NBTTagCompound command = edits.poll();
            if (command == null) break;
            long id = command.func_74763_f("Seq");
            if (command.func_74763_f("Session") != session || id <= sequence) continue;
            sequence = id;
            note = "";
            apply(command);
            refresh = true;
        }
        ticks++;
        if (!refresh && (ticks % 5 != 0 || rendered == ledger.version && ticks % 20 != 0)) return;
        NBTTagCompound view = view();
        if (!view.equals(previous)) {
            JingweiMessage.render(owner, field_75152_c, view);
            previous = view;
        }
        rendered = ledger.version;
        refresh = false;
    }
    private boolean current(NBTTagCompound command) {
        return command.func_74763_f("Layout") == layout && command.func_74762_e("Tab") == tab
            && command.func_74762_e("Page") == page && command.func_74762_e("Scope") == scope;
    }
    private void apply(NBTTagCompound message) {
        String action = message.func_74779_i("Action");
        int value = message.func_74762_e("Value");
        boolean sameSelection = selection == message.func_74763_f("Selection")
            && (focus == null || ledger.slots.get(focus.slot) == focus && focus.slot == message.func_74762_e("Focus"));
        if (tab == BOARD) {
            if (!current(message) || !sameSelection || focus == null) return;
            if ("closeBoard".equals(action)) {
                tab = 0;
                page = patternPage;
                layout++;
            } else if ("page".equals(action)) {
                page = Math.max(0, Math.min((focus.tools.capacity - 1) / 10, value));
                layout++;
            } else if ("marker".equals(action) && value >= 0 && value < 20
                    && value % 10 + page * 10 < focus.tools.capacity && tokens[value] != 0
                    && tokens[value] == message.func_74763_f("Token")
                    && positions[value] == message.func_74762_e("Slot")
                    && focus.revision == message.func_74763_f("Revision")) {
                editMarker(value, message);
            }
            return;
        }
        switch (action) {
            case "search":
                String text = message.func_74779_i("Text");
                if (text.length() > 48 || tab != 0) return;
                follow = null;
                query = text.trim().toLowerCase(Locale.ROOT);
                clearMarks();
                patternPage = page = 0;
                layout++;
                return;
            case "tab":
                if (value < 0 || value > 4 || tab == value) return;
                if (tab == 0) patternPage = page;
                tab = value;
                if (focus == null && tab > 0 && tab < 3) scope = COMMON;
                page = tab == 0 ? patternPage : 0;
                layout++;
                return;
            case "scope":
                if (tab < 1 || tab > 2 || value < PRIVATE || value > RECORDED) return;
                if (value != COMMON && focus == null) return;
                scope = value;
                page = 0;
                layout++;
                return;
            case "page":
                if (previous == null || !current(message)) return;
                browsing = true;
                follow = null;
                page = Math.max(0, Math.min(previous.func_74762_e("Pages") - 1, value));
                if (tab == 0) patternPage = page;
                layout++;
                return;
            case "group":
                String key = message.func_74779_i("Key");
                if (tab != 0 || !current(message) || !categories.containsKey(key)) return;
                browsing = true;
                group = key;
                query = "";
                follow = null;
                clearMarks();
                select(null);
                patternPage = page = 0;
                layout++;
                return;
            case "import":
                JingweiPattern last = null;
                for (int i = 0; i < 36; i++) {
                    JingweiPattern added = transfer(i);
                    if (added != null) last = added;
                }
                if (last != null) reveal(last);
                else note = ledger.slots.size() >= ledger.capacity ? "no_space" : "insert_only";
                return;
            case "expand":
                note = "expand_master";
                return;
        }
        if (!current(message)) return;
        switch (action) {
            case "board": case "select": case "mark": case "quickTake": case "pickup": case "place": case "marker":
                if (value < 0 || value >= PAGE || tokens[value] == 0 || tokens[value] != message.func_74763_f("Token")
                        || positions[value] != message.func_74762_e("Slot")) return;
                if ("marker".equals(action)) {
                    if (tab != 0 && (tab >= 3 || scope == COMMON || sameSelection && focus != null && scope == PRIVATE))
                        editMarker(value, message);
                } else if (tab == 0) gridAction(action, value, message);
                return;
            case "markAll":
                if (tab != 0) return;
                if (!marked.isEmpty()) clearMarks();
                else {
                    for (JingweiPattern p : filtered) if (ledger.slots.get(p.slot) == p && matches(p)) marked.add(p);
                    selection++;
                }
                return;
        }
        if (!sameSelection || focus != null && !matches(focus)) return;
        if (focus == null && (marked.isEmpty() || !action.equals("refund") && !action.equals("take"))) return;
        if (action.equals("next")) {
            if (!focus.current(ledger) || focus.options.isEmpty()) return;
            choice = Math.floorMod(Math.max(0, choice) + Integer.signum(value), focus.options.size());
            return;
        }
        if (focus != null && !focus.stock.empty() && (action.equals("auto") || action.equals("bind")
                || action.equals("paste"))) { note = "pending"; return; }
        if (action.equals("auto")) {
            focus.configure();
            choice = -1;
            focus.classify(ledger);
            keepVisible();
            ledger.catalogue();
            ledger.schedule();
            return;
        }
        if (action.equals("bind")) {
            focus.classify(ledger);
            PatternRoute route = focus.options.get(message.func_74779_i("Key"));
            if (route == null) return;
            focus.bind(route);
            keepVisible();
            ledger.catalogue();
            ledger.schedule();
            return;
        }
        if (action.equals("copy")) {
            clipboard = focus.tools.save();
            note = "copied";
            return;
        }
        Collection<JingweiPattern> batch = marked.isEmpty() ? Collections.singleton(focus) : new ArrayList<>(marked);
        for (JingweiPattern pattern : batch) {
            if (ledger.slots.get(pattern.slot) != pattern || !matches(pattern)) continue;
            switch (action) {
                case "pause": pattern.paused = value != 0; break;
                case "priority":
                    ledger.pending.remove(pattern);
                    pattern.priority = Math.max(-999, Math.min(999, pattern.priority + Integer.signum(value)));
                    if (pattern.details != null) pattern.details.setPriority(pattern.priority);
                    break;
                case "refund": ledger.refund(pattern); continue;
                case "paste":
                    if (clipboard == null) return;
                    if (!pattern.stock.empty()) { note = "pending"; continue; }
                    pattern.tools.load(clipboard);
                    pattern.configure();
                    break;
                case "batch":
                    if (value != 0 && value != 1) return;
                    if (!pattern.stock.empty()) { note = "pending"; continue; }
                    if (value == 1 && pattern.multiplier != 1 && !pattern.decode(player.field_70170_p, 1)) {
                        note = "bad_scale"; continue;
                    }
                    pattern.automatic = value == 1;
                    break;
                case "scale":
                    int factor = value > 0 ? pattern.multiplier * 2 : Math.max(1, pattern.multiplier / 2);
                    if (!pattern.stock.empty()) { note = "pending"; continue; }
                    if (factor > JingweiPattern.MAX_MULTIPLIER) { note = "scale_limit"; continue; }
                    if (!pattern.decode(player.field_70170_p, factor)) { note = "bad_scale"; continue; }
                    pattern.automatic = false;
                    break;
                case "take": take(pattern, false); continue;
                default: return;
            }
            ledger.network.changed(pattern);
            ledger.changed(pattern);
        }
        ledger.catalogue();
        ledger.schedule();
    }
    private void gridAction(String action, int index, NBTTagCompound command) {
        int slot = positions[index];
        JingweiPattern target = (JingweiPattern) visible[index];
        if (ledger.slots.get(slot) != target) return;
        ItemStack held = player.field_71071_by.func_70445_o();
        if ("place".equals(action)) {
            if (held == null || !ItemStack.func_77989_b(held,
                    ItemStack.func_77949_a(command.func_74775_l("Expected")))) return;
            JingweiPattern added = ledger.installAt(held, target == null ? slot : -1);
            if (added == null) note = ledger.slots.size() >= ledger.capacity ? "no_space" : "insert_only";
            else {
                if (held.field_77994_a == 0) player.field_71071_by.func_70437_b(null);
                reveal(added);
            }
            ((EntityPlayerMP) player).func_71113_k();
            return;
        }
        if (target == null || !matches(target)) return;
        if ("board".equals(action)) {
            select(target);
            follow = null;
            browsing = true;
            patternPage = page;
            tab = BOARD;
            page = 0;
            layout++;
            return;
        }
        if (held != null) return;
        if ("quickTake".equals(action) || "pickup".equals(action)) {
            if (take(target, "pickup".equals(action))) {
                ledger.catalogue();
                ledger.schedule();
            }
            return;
        }
        if ("mark".equals(action)) {
            if (!marked.add(target)) marked.remove(target);
            selection++;
        }
        browsing = true;
        follow = target;
        select(target);
    }

    private boolean take(JingweiPattern pattern, boolean cursor) {
        if (pattern.refunding || !pattern.stock.empty()) { note = "pending"; return false; }
        ItemStack actual = pattern.encoded.func_77946_l();
        if (cursor) {
            if (player.field_71071_by.func_70445_o() != null) return false;
            player.field_71071_by.func_70437_b(actual);
            ((EntityPlayerMP) player).func_71113_k();
        } else if (!storeOne(actual)) {
            note = "full";
            return false;
        }
        ledger.slots.remove(pattern.slot);
        ledger.pending.remove(pattern);
        if (marked.remove(pattern)) selection++;
        if (focus == pattern) select(null);
        return true;
    }

    // InventoryPlayer.addItemStackToInventory discards overflow for creative players.
    // Commit exactly one encoded item, including its original damage and NBT, or do nothing.
    private boolean storeOne(ItemStack actual) {
        Slot empty = null;
        for (int i = 0; i < 36; i++) {
            Slot slot = func_75139_a(i);
            if (!slot.func_75214_a(actual) || slot.func_75219_a() <= 0) continue;
            ItemStack stack = slot.func_75211_c();
            if (stack == null) {
                if (empty == null) empty = slot;
            } else if (stack.func_77969_a(actual) && ItemStack.func_77970_a(stack, actual)
                    && stack.field_77994_a < Math.min(stack.func_77976_d(), slot.func_75219_a())) {
                stack.field_77994_a++;
                slot.func_75218_e();
                return true;
            }
        }
        if (empty == null) return false;
        empty.func_75215_d(actual);
        return true;
    }

    private JingweiMarkers markers() {
        if (tab == BOARD) return focus.tools;
        if (tab >= 3) return ledger.shared;
        if (scope == COMMON) return ledger.common;
        return scope == RECORDED ? focus.recorded : focus.tools;
    }
    private Object markerAt(int index) {
        JingweiMarkers set = markers();
        return tab == 2 || tab == 4 ? set.fluids.get(index) : set.items.get(index);
    }
    private void editMarker(int pos, NBTTagCompound command) {
        int index = positions[pos];
        boolean fluid = tab == BOARD ? pos >= 10 : tab == 2 || tab == 4;
        if ((fluid ? (Object)markers().fluids.get(index) : markers().items.get(index)) != visible[pos]) return;
        if ((tab == BOARD || tab < 3 && scope == PRIVATE) && !focus.stock.empty()) { note = "pending"; return; }
        ItemStack sample = null;
        if (command.func_74764_b("Sample")) {
            sample = ItemStack.func_77949_a(command.func_74775_l("Sample"));
            if (sample == null) return;
        } else if (command.func_74767_n("Cursor")) {
            sample = player.field_71071_by.func_70445_o();
            if (sample == null) return;
        }
        if ((tab == 1 || tab == BOARD && !fluid) && sample != null) {
            ItemStack tool = sample.func_77946_l();
            tool.field_77994_a = 0;
            if (!JingweiMarkers.reusable(tool)) { note = "bad_tool"; return; }
        }
        if (!markers().set(index, fluid, sample)) {
            if (sample != null) note = fluid && !JingweiMarkers.carrier(sample) ? "bad_fluid" : "bad_marker";
            return;
        }
        if (tab != BOARD && (tab >= 3 || scope == COMMON)) ledger.commonChanged();
        else {
            focus.configure();
            choice = -1;
            focus.classify(ledger);
            ledger.catalogue();
            ledger.schedule();
        }
    }

    private static ItemStack icon(JingweiPattern pattern) {
        if (pattern.details == null) return pattern.encoded;
        IAEStack<?>[] products = pattern.details.getCondensedAEOutputs();
        if (products != null) for (IAEStack<?> product : products) {
            if (product instanceof IAEItemStack) return ((IAEItemStack) product).getItemStack();
            if (product instanceof IAEFluidStack) return ItemFluidPacket.newDisplayStack(((IAEFluidStack) product).getFluidStack());
            if (product != null && EssentiaWorks.aspect(product) != null) return product.getItemStackForNEI();
        }
        return pattern.encoded;
    }
    private static void display(NBTTagCompound out, String key, ItemStack icon) {
        if (icon == null) return;
        ItemStack item = icon.func_77946_l();
        item.field_77994_a = 1;
        out.func_74782_a(key, item.func_77955_b(new NBTTagCompound()));
    }
    private boolean matches(JingweiPattern p) {
        if (query.isEmpty()) return "".equals(group) || p.category(ledger).equals(group);
        if (query.equals("#" + (p.slot + 1))) return true;
        ItemStack stack = icon(p);
        return stack != null && (stack.func_82833_r() + " " + stack.func_77977_a()).toLowerCase(Locale.ROOT).contains(query);
    }
    private void keepVisible() {
        follow = focus;
        if (query.isEmpty() && !focus.category(ledger).equals(group)) moveTo(focus);
    }
    private JingweiPattern at(int index) {
        return index >= 0 && index < filtered.size() ? filtered.get(index) : null;
    }
    private String title(String category) {
        if ("@offline".equals(category) && ledger.network.connected()) return "@no_pool";
        if ("@nac".equals(category)) return "微纳旧板  转 NAC 智能分配";
        if (category.isEmpty() || category.startsWith("@")) return category;
        for (RecipeMap<?> map : ledger.known) if (category.equals(map.unlocalizedName)) return MegaStages.title(map);
        return category;
    }
    private void groups() {
        categories.clear();
        categories.put("", 0);
        for (MegaLayout.Kind kind : MegaLayout.Kind.values()) {
            for (RecipeMap<?> map : MegaStages.maps(kind))
                if (ledger.known.contains(map)) categories.put(map.unlocalizedName, 0);
        }
        for (RecipeMap<?> map : ledger.known) categories.putIfAbsent(map.unlocalizedName, 0);
        for (String status : new String[]{"@choose", "@offline", "@identify", "@unmatched", "@expired",
                "@invalid", "@capacity", "@nac"}) categories.put(status, 0);
        for (JingweiPattern p : ledger.slots.values()) categories.merge(p.category(ledger), 1, Integer::sum);
        categories.put("", ledger.slots.size());
        if (group != null && categories.containsKey(group)
                && (browsing || categories.get(group) > 0 || ledger.slots.isEmpty()) && (!"@offline".equals(group)
                || ledger.known.isEmpty() || categories.get(group) > 0)
                && (!"@identify".equals(group) || categories.get(group) > 0)) return;
        browsing = false;
        group = categories.keySet().stream().filter(key -> !key.startsWith("@") && !key.isEmpty())
            .filter(key -> categories.get(key) > 0).findFirst().orElseGet(() -> categories.keySet().stream()
                .filter(key -> !key.isEmpty() && categories.get(key) > 0).findFirst()
                .orElseGet(() -> categories.keySet().stream().filter(key -> !key.isEmpty() && !key.startsWith("@"))
                    .findFirst().orElse("@offline")));
        patternPage = 0;
        if (tab == 0) page = 0;
        clearMarks();
        layout++;
    }
    private NBTTagCompound view() {
        NBTTagCompound out = new NBTTagCompound();
        if (focus != null && ledger.slots.get(focus.slot) == focus) {
            if (!focus.current(ledger)) choice = -1;
            focus.classify(ledger);
        }
        if (tab == BOARD && (focus == null || ledger.slots.get(focus.slot) != focus)) {
            tab = 0;
            page = patternPage;
            layout++;
        }
        if (tab != BOARD) groups();
        if (follow != null && ledger.slots.get(follow.slot) == follow && query.isEmpty()
                && !follow.category(ledger).equals(group)) moveTo(follow);
        filtered.clear();
        for (JingweiPattern p : ledger.slots.values()) if (matches(p)) filtered.add(p);
        if (marked.removeIf(p -> ledger.slots.get(p.slot) != p || !matches(p))) selection++;
        int count = Math.max(1, filtered.size());
        if (tab == 0) patternPage = page;
        patternPage = Math.min(patternPage, (count - 1) / PAGE);
        int first = patternPage * PAGE;
        boolean onPage = false;
        JingweiPattern fallback = null;
        for (int i = first; i < first + PAGE; i++) {
            JingweiPattern p = at(i);
            if (p == null) continue;
            if (fallback == null) fallback = p;
            if (p == focus) onPage = true;
        }
        if (!onPage && tab != BOARD) {
            // Never silently redirect a per-pattern edit to a replacement in the same slot.
            if (tab > 0 && tab < 3 && scope != COMMON) { tab = 0; layout++; }
            select(fallback);
        }
        if (tab == 0) page = patternPage;
        out.func_74772_a("Session", session);
        out.func_74772_a("Ack", sequence);
        out.func_74772_a("Layout", layout);
        out.func_74772_a("Selection", selection);
        out.func_74778_a("Query", query);
        out.func_74768_a("Scope", scope);
        out.func_74768_a("Focus", focus == null ? -1 : focus.slot);
        out.func_74778_a("Group", query.isEmpty() ? title(group) : "@search_page");
        out.func_74778_a("GroupKey", query.isEmpty() ? group : "@search_page");
        NBTTagList navigation = new NBTTagList();
        categories.forEach((key, amount) -> {
            if (key.startsWith("@") && amount == 0 && !key.equals(group) && !key.equals("@choose")) return;
            NBTTagCompound option = new NBTTagCompound();
            option.func_74778_a("Key", key);
            option.func_74778_a("Title", title(key));
            option.func_74768_a("Count", amount);
            navigation.func_74742_a(option);
        });
        out.func_74782_a("Groups", navigation);
        out.func_74768_a("Connected", ledger.known.size());
        out.func_74768_a("Filtered", filtered.size());
        out.func_74768_a("Tab", tab);
        out.func_74768_a("Capacity", ledger.capacity);
        out.func_74768_a("Size", ledger.slots.size());
        out.func_74768_a("Pending", ledger.pending.size());
        out.func_74768_a("Marked", marked.size());
        out.func_74757_a("Copied", clipboard != null);
        out.func_74757_a("Active", ledger.operational());
        out.func_74757_a("Mirror", hatch != ledger);
        out.func_74778_a("Note", note);
        out.func_74757_a("Escrow", !ledger.escrow.empty());
        // Display positions are ephemeral; occupied cells continue to address the physical slots.
        int size = tab == 0 ? ((count + PAGE - 1) / PAGE) * PAGE : markers().capacity;
        int pages = tab == BOARD ? (size + 9) / 10 : (size + PAGE - 1) / PAGE;
        page = Math.min(page, pages - 1);
        out.func_74768_a("Page", page);
        out.func_74768_a("Pages", pages);
        NBTTagList grid = new NBTTagList();
        for (int i = 0; i < PAGE; i++) {
            int pos = PAGE * page + i;
            if (tab == BOARD) pos = page * 10 + i % 10;
            if (pos >= size && tab != BOARD) { tokens[i] = 0; visible[i] = null; continue; }
            NBTTagCompound cell = new NBTTagCompound();
            Object identity;
            if (tab == 0) {
                JingweiPattern p = at(pos);
                identity = p;
                pos = p == null ? -1 : p.slot;
                if (p != null) {
                    cell.func_74778_a("Stage", title(p.category(ledger)));
                    display(cell, "Icon", icon(p));
                    cell.func_74757_a("Marked", marked.contains(p));
                    cell.func_74757_a("Busy", !p.stock.empty());
                    cell.func_74757_a("Stopped", !p.active() || p.slot >= ledger.capacity);
                    cell.func_74757_a("Unresolved", !p.resolved());
                }
            } else if (tab == BOARD) {
                boolean fluid = i / 10 % 2 == 1;
                JingweiMarkers set = i < 20 ? focus.tools : focus.recorded;
                identity = fluid ? set.fluids.get(pos) : set.items.get(pos);
                display(cell, "Icon", set.display(pos, fluid));
            } else {
                identity = markerAt(pos);
                display(cell, "Icon", markers().display(pos, tab == 2 || tab == 4));
            }
            if (tokens[i] == 0 || visible[i] != identity || positions[i] != pos) tokens[i] = ++nonce;
            positions[i] = pos;
            visible[i] = identity;
            cell.func_74768_a("Slot", pos);
            cell.func_74772_a("Token", tokens[i]);
            grid.func_74742_a(cell);
        }
        out.func_74782_a("Grid", grid);
        if (focus != null) describe(out);
        else preview(out, null);
        return out;
    }
    // Cap each strip at four visible icons. Totals still count every configured type.
    private static void sample(NBTTagList entries, ItemStack item, long amount, boolean fluid) {
        if (entries.func_74745_c() >= 4) return;
        NBTTagCompound entry = new NBTTagCompound();
        display(entry, "Icon", item);
        entry.func_74772_a("Qty", amount);
        entry.func_74757_a("Fluid", fluid);
        entries.func_74742_a(entry);
    }
    private static void fluidSample(NBTTagList entries, FluidStack fluid, long amount) {
        if (entries.func_74745_c() >= 4) return;
        FluidStack display = fluid.copy();
        display.amount = 1;
        sample(entries, ItemFluidPacket.newDisplayStack(display), amount, true);
    }
    private static void markerPreview(NBTTagCompound out, String key, JingweiMarkers markers) {
        NBTTagList list = new NBTTagList();
        if (markers != null) {
            out.func_74768_a(key + "Size", markers.items.size() + markers.fluids.size());
            for (ItemStack item : markers.items.values()) sample(list, item, 0, false);
            for (FluidStack fluid : markers.fluids.values()) fluidSample(list, fluid, 0);
        }
        out.func_74782_a(key, list);
    }
    private void preview(NBTTagCompound out, PatternRoute route) {
        markerPreview(out, "Tool", focus == null ? null : focus.tools);
        markerPreview(out, "Auto", focus == null ? null : focus.recorded);
        markerPreview(out, "Common", ledger.common);
        NBTTagList incoming = new NBTTagList(), shared = new NBTTagList();
        if (focus != null && focus.bill != null) {
            JingweiStock bill = focus.bill;
            out.func_74768_a("BillSize", bill.items.size() + bill.fluids.size());
            bill.items.forEach((id, count) -> sample(incoming, id.getItemStack(1), count, false));
            bill.fluids.forEach((id, count) -> fluidSample(incoming, id.getFluidStack(1), count));
        }
        if (route == null || tab >= 3) {
            out.func_74768_a("SupplySize", ledger.shared.items.size() + ledger.shared.fluids.size());
            for (ItemStack item : ledger.shared.items.values()) sample(shared, item, 0, false);
            for (FluidStack fluid : ledger.shared.fluids.values()) fluidSample(shared, fluid, 0);
        } else {
            out.func_74768_a("SupplySize", route.supplyItems.length + route.supplyFluids.length);
            for (ItemStack item : route.supplyItems) sample(shared, item, (long) route.copies * item.field_77994_a, false);
            for (FluidStack fluid : route.supplyFluids) fluidSample(shared, fluid, (long) route.copies * fluid.amount);
        }
        out.func_74782_a("Bill", incoming);
        out.func_74782_a("Supply", shared);
    }
    private void shortage(NBTTagCompound out, PatternRoute route) {
        if (!ledger.escrow.empty()) return;
        for (ItemStack item : route.supplyItems) {
            long missing = item.field_77994_a - ledger.withdraw(item, item.field_77994_a, Actionable.SIMULATE);
            if (missing <= 0) continue;
            display(out, "Missing", item);
            out.func_74772_a("Deficit", missing);
            return;
        }
        for (FluidStack fluid : route.supplyFluids) {
            long missing = fluid.amount - ledger.withdraw(fluid, fluid.amount, Actionable.SIMULATE);
            if (missing <= 0) continue;
            display(out, "Missing", ItemFluidPacket.newDisplayStack(fluid.copy()));
            out.func_74772_a("Deficit", missing);
            out.func_74757_a("Liquid", true);
            return;
        }
    }
    private JingweiPattern diagnosed;
    private long diagnosedRevision, diagnosedGeneration;
    private String missingTools = "";

    private void describe(NBTTagCompound out) {
        display(out, "Product", icon(focus));
        out.func_74768_a("Factor", focus.multiplier);
        out.func_74772_a("Revision", focus.revision);
        out.func_74757_a("BatchOrder", focus.automatic);
        out.func_74768_a("Priority", focus.priority);
        out.func_74757_a("Manual", focus.manual());
        out.func_74757_a("Paused", focus.paused);
        out.func_74768_a("Items", focus.stock.items.size());
        out.func_74768_a("Fluids", focus.stock.fluids.size());
        PatternRoute bound = focus.route(ledger, ledger.network.maps());
        out.func_74778_a("Stage", title(focus.category(ledger)));
        if (focus.details != null && focus.options.isEmpty() && !ledger.known.isEmpty()) {
            if (diagnosed != focus || diagnosedRevision != focus.revision || diagnosedGeneration != ledger.network.generation) {
                diagnosed = focus;
                diagnosedRevision = focus.revision;
                diagnosedGeneration = ledger.network.generation;
                missingTools = PatternRoute.missingTools(ledger,focus);
            }
            out.func_74778_a("MissingTools",missingTools);
        }
        if (focus.details == null) { preview(out, null); out.func_74778_a("Status", "invalid"); return; }
        preview(out, bound);
        List<PatternRoute> choices = new ArrayList<>(focus.options.values());
        if (choice < 0 || choice >= choices.size()) choice = Math.max(0, choices.indexOf(bound));
        out.func_74768_a("Options", choices.size());
        if (!choices.isEmpty()) {
            PatternRoute option = choices.get(choice);
            out.func_74768_a("Choice", choice);
            out.func_74778_a("Map", MegaStages.title(option.map));
            out.func_74778_a("Key", option.key);
            out.func_74768_a("EU", option.recipe.mEUt);
            out.func_74768_a("Ticks", option.recipe.mDuration);
            out.func_74768_a("Copies", option.copies);
            out.func_74757_a("Bound", option == bound);
        }
        String status;
        if (focus.slot >= ledger.capacity) status = "over_capacity";
        else if (focus.refunding) status = "returning";
        else if (focus.paused) status = "paused";
        else if (ledger.known.isEmpty()) status = ledger.network.connected() ? "no_pool" : "unknown";
        else if (!ledger.operational()) status = "offline";
        else if (bound == null && !focus.binding.isEmpty()) status = "expired";
        else if (bound == null) status = choices.isEmpty() ? focus.issue : "conflict";
        else if (focus.stock.empty()) status = "waiting";
        else {
            JingweiHatch source = ledger.network.endpoint(bound);
            if (source == null) { out.func_74778_a("Status", "connecting"); return; }
            int count = new JingweiOrder(source, ledger, focus, bound).available(Integer.MAX_VALUE);
            out.func_74768_a("Available", count);
            status = count > 0 ? "ready" : "supply";
            if (count == 0) shortage(out, bound);
        }
        out.func_74778_a("Status", status);
    }
}
