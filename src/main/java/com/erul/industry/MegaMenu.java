package com.erul.industry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import java.math.BigInteger;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** Only the three visible rows are synchronized. Viewer page and number entry belong to this container. */
final class MegaMenu extends Container {
    static final int CHECK = 1, ENABLE = 2, DISABLE = 3, TREE = 4, PREV = 5, NEXT = 6, MAX = 7,
        BEGIN = 10, APPLY = 11, CYCLE = 12, LOCK = 13, RELEASE = 14, DIGIT = 20, POWER = 40, SELECT = 64;
    static final int SOURCE_BACK = 15, SOURCE_NEXT = 16, FOCUS = 17, LOCATE = 30;
    static final int FLAGS = 0, STAGE = 1, LIMIT = 2, CEILING = 3, SPEED = 4, PERCENT = 5, LANES = 6,
        STEP = 7, STATUS = 8, COUNT = 9, PAGE = 10, DRAW = 11, WORDS = 5, WAIT = DRAW + WORDS,
        ACCESS = WAIT + 1, DETAIL = ACCESS + 2, TEXT = 20, HATCH = DETAIL + TEXT, CHOICE = HATCH + 1, MODE = CHOICE + TEXT, QUOTE = MODE + 1,
        TARGET = QUOTE + 1, SOURCE_PAGE = TARGET + 1, SOURCES = SOURCE_PAGE + 1, TOKEN = SOURCES + 1,
        BUSY = TOKEN + 1, LIST = BUSY + 1, ENTRY = 5, ROWS = LIST + 3 * ENTRY;
    static final int TABLE = 0, PARALLEL = 1, STATE = 2, DONE = 3, TOTAL = 5, PRODUCT = 7, DAMAGE = 8,
        REMAINING = 9, EU = 11, STARTUP = EU + WORDS, RATE = STARTUP + 2, PARTICLE = RATE + 1, FLUX = PARTICLE + 1,
        ROUTE = FLUX + 2, X = ROUTE + 1, Y = X + 1, Z = Y + 1, DIM = Z + 1, PAID = DIM + 1, OLD = PAID + 1;
    static final int REQUIRED = OLD + 8, STRIDE = REQUIRED + 1, VISIBLE = 3, FAULTS = ROWS + STRIDE * VISIBLE;
    static final int OCCUPIED = FAULTS + FaultList.SIZE;
    final MegaIndustry machine;
    final int[] data = new int[OCCUPIED + 1];
    private final EntityPlayer viewer;
    private final RecipeMap<?>[] openedStages;
    private final FaultList faults = new FaultList();
    private int page, refresh, choice, quote;
    private boolean wasLocked;
    private String preview = "";
    private MegaInput focus;
    private int sourcePage, token, shownRevision;
    private final MegaInput[] shown = new MegaInput[VISIBLE];
    private final int[] versions = new int[VISIBLE];
    private void changeFocus(MegaInput input) {
        focus = input;
        choice = 0;
        preview = "";
        requested = -1;
        token++;
    }
    private boolean current() {
        return focus.live(machine) && (focus == machine.ordinary || machine.sockets.get(focus.id) == focus)
            && focus.revision == shownRevision;
    }
    private boolean confirmed() {
        long received = requested;
        requested = -1;
        return received == token && current();
    }
    private void sources(int[] next) {
        if (!focus.live(machine) || focus != machine.ordinary && machine.sockets.get(focus.id) != focus)
            changeFocus(machine.ordinary);
        java.util.List<MegaInput> inputs = new java.util.ArrayList<>();
        inputs.add(machine.ordinary);
        for (MegaInput input : machine.sockets.values()) if (input.live(machine)) inputs.add(input);
        sourcePage = Math.min(sourcePage, (inputs.size()-1)/VISIBLE);
        next[TARGET] = inputs.indexOf(focus);
        next[SOURCES] = inputs.size();
        next[SOURCE_PAGE] = sourcePage;
        next[BUSY] = focus != machine.ordinary && focus.busy(machine) ? 1 : 0;
        if (shownRevision != focus.revision) { shownRevision = focus.revision; token++; }
        for (int row = 0; row < VISIBLE; row++) {
            int index = sourcePage*VISIBLE+row, at = LIST+row*ENTRY;
            MegaInput input = index < inputs.size() ? inputs.get(index) : null;
            if (shown[row] != input || input != null && versions[row] != input.revision) token++;
            shown[row] = input;
            if (input == null) continue;
            versions[row] = input.revision;
            next[at] = input.stage(machine)+1;
            if (input.port == null) continue;
            IGregTechTileEntity b = input.port.getBaseMetaTileEntity();
            next[at+1] = b.getXCoord();
            next[at+2] = b.getYCoord();
            next[at+3] = b.getZCoord();
            next[at+4] = input.busy(machine) ? 1 : 0;
        }
        next[TOKEN] = token;
    }
    private long nextCheck, requested = -1;
    long feedback;

    MegaMenu(EntityPlayer player, MegaIndustry machine) {
        this.machine = machine;
        focus = machine.ordinary;
        this.openedStages = machine.maps;
        this.viewer = player;
        for (int row = 0; row < 4; row++) for (int col = 0; col < 9; col++) {
            int slot = row == 3 ? col : 9 + row * 9 + col;
            func_75146_a(new Slot(player.field_71071_by, slot, 14 + col * 18, 130 + row * 18 + (row == 3 ? 4 : 0)));
        }
        if (machine.kind == MegaLayout.Kind.STAR || machine.kind == MegaLayout.Kind.MATTER) {
            func_75146_a(new Slot(machine, machine.getControllerSlotIndex(), 176, 7) {
                @Override public boolean func_75214_a(ItemStack s) { return sample(s); }
                @Override public int func_75219_a() { return 1; }
            });
        }
    }

    private boolean sample(ItemStack s) {
        return machine.kind == MegaLayout.Kind.STAR ? MegaNano.chamber(s) : BioProcesses.selector(s);
    }

    @Override public boolean func_75145_c(EntityPlayer player) {
        IGregTechTileEntity base = machine.getBaseMetaTileEntity();
        return machine.maps == openedStages && player == viewer && base != null && base.getMetaTileEntity() == machine && machine.isValid()
            && player.field_70170_p == base.getWorld() && (base.isClientSide() || base.func_70300_a(player))
            && player.func_70092_e(base.getXCoord() + .5, base.getYCoord() + .5, base.getZCoord() + .5) <= 64;
    }

    @Override public ItemStack func_82846_b(EntityPlayer player, int i) {
        if (!func_75145_c(player) || i < 0 || i >= field_75151_b.size()) return null;
        Slot from = func_75139_a(i);
        if (!from.func_75216_d()) return null;
        ItemStack stack = from.func_75211_c(), copy = stack.func_77946_l();
        if (i == 36) {
            if (!func_75135_a(stack, 0, 36, true)) return null;
        } else if (field_75151_b.size() > 36 && sample(stack) && !func_75139_a(36).func_75216_d()) {
            func_75139_a(36).func_75215_d(stack.func_77979_a(1));
        } else if (!func_75135_a(stack, i < 27 ? 27 : 0, i < 27 ? 36 : 27, false)) return null;
        if (stack.field_77994_a == 0) from.func_75215_d(null);
        else from.func_75218_e();
        return copy;
    }

    @Override public boolean func_75140_a(EntityPlayer player, int action) {
        if (!func_75145_c(player) || player.field_70170_p.field_72995_K) return false;
        IGregTechTileEntity base = machine.getBaseMetaTileEntity();
        refresh = 0;
        if (action == SOURCE_BACK || action == SOURCE_NEXT) {
            sourcePage = Math.max(0, sourcePage + (action == SOURCE_NEXT ? 1 : -1));
            return true;
        }
        if (action >= FOCUS && action < FOCUS+VISIBLE || action >= LOCATE && action < LOCATE+VISIBLE) {
            if (!confirmed()) return false;
            int row = action >= LOCATE ? action-LOCATE : action-FOCUS;
            MegaInput input = shown[row];
            if (input == null || versions[row] != input.revision || !input.live(machine)
                || input != machine.ordinary && machine.sockets.get(input.id) != input) return false;
            if (action < LOCATE) changeFocus(input);
            else if (input.port != null) {
                IGregTechTileEntity b = input.port.getBaseMetaTileEntity();
                faults.reset();
                faults.mark(4,b.getXCoord(),b.getYCoord(),b.getZCoord());
            }
            return true;
        }
        if (action >= CYCLE && action <= RELEASE) {
            int stage = focus.stage(machine);
            if (focus != machine.ordinary || !current() || stage < 0 || !AssemblyWorks.selectable(machine.maps[stage])) return false;
            if (action == CYCLE) { choice++; return true; }
            // A second viewer or an input change can replace a menu row before this click arrives.
            long displayed = requested;
            requested = -1;
            if (displayed != quote || preview.isEmpty()) return false;
            if (action == LOCK && (wasLocked || !focus.lockedRecipe.isEmpty()
                    || !focus.choices.containsKey(preview))) return false;
            if (action == RELEASE && (!wasLocked || !preview.equals(focus.lockedRecipe))) return false;
            focus.lockedRecipe = action == RELEASE ? "" : preview;
            focus.lockedProduct = focus.choices.getOrDefault(focus.lockedRecipe, "");
            focus.revision++;
            machine.func_70296_d();
            return true;
        }
        if (action == TREE) return machine.upgrades.open(base, player);
        if (action == CHECK || action == ENABLE) {
            long tick = base.getWorld().func_82737_E();
            if (tick < nextCheck) return false;
            nextCheck = tick + 10;
            faults.reset();
            boolean ok = machine.inspect(faults);
            if (ok && action == ENABLE) base.enableWorking();
            return ok || action == CHECK;
        }
        if (action == DISABLE) { base.disableWorking(); return true; }
        if (action == PREV || action == NEXT) {
            page = Math.max(0, Math.min(lastPage(), page + (action == PREV ? -1 : 1)));
            return true;
        }
        // C11PacketEnchantItem has a one-byte button id. Stage digits, then validate one atomic submission.
        if (action == BEGIN) { requested = 0; return true; }
        if (action >= DIGIT && action < DIGIT + 10 && requested >= 0) {
            requested = requested * 10 + action - DIGIT;
            if (requested > Integer.MAX_VALUE) requested = -1;
            return requested >= 0;
        }
        if (action == APPLY) {
            if (requested < 1 || requested > machine.upgrades.parallel()) return false;
            machine.limit = (int) requested;
            requested = -1;
        } else if (action == MAX) machine.limit = Integer.MAX_VALUE;
        else if (action >= POWER && action <= POWER + MegaIndustry.UNLIMITED) machine.powerStep = action - POWER;
        else if (action >= SELECT && action < SELECT + machine.maps.length) {
            if (!confirmed() || !focus.assign(machine, action - SELECT)) return false;
        }
        else return false;
        machine.func_70296_d();
        return true;
    }

    private int lastPage() {
        int count = machine.jobs.isEmpty() ? machine.recent.size() : machine.jobs.size();
        return Math.max(0, (count - 1) / VISIBLE);
    }
    private static void put(int[] target, int index, long value) {
        target[index] = (int) value;
        target[index + 1] = (int) (value >>> 32);
    }
    long number(int index) { return (data[index] & 0xffffffffL) | ((long) data[index + 1] << 32); }
    private static void put(int[] target, int index, BigInteger value) {
        for (int i = 0; i < WORDS; i++) target[index + i] = value.shiftRight(i * 32).intValue();
    }
    BigInteger wide(int index) {
        BigInteger value = BigInteger.ZERO;
        for (int i = WORDS - 1; i >= 0; i--) value = value.shiftLeft(32).add(BigInteger.valueOf(data[index + i] & 0xffffffffL));
        return value;
    }
    private static void put(int[] target, int index, String value, int words) {
        for (int i = 0; i < value.length() && i < words * 2; i++)
            target[index + i / 2] |= value.charAt(i) << (16 * (i & 1));
    }
    String message(int index, int words) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < words * 2; i++) {
            char c = (char) (data[index + i / 2] >>> (16 * (i & 1)));
            if (c == 0) break;
            result.append(c);
        }
        return result.toString();
    }
    boolean unlocked(int index) {
        return index >= 0 && index < 64 && (data[ACCESS + index / 32] & (1 << (index % 32))) != 0;
    }

    private void row(int[] target, int i, MegaJob job) {
        target[i + TABLE] = job.stage < 0 ? -1 : job.stage + 1;
        if (job.stage < 0) put(target, i + OLD, job.name, 8);
        target[i + PARALLEL] = job.count;
        target[i + REQUIRED] = job.voltage;
        target[i + STATE] = job.state.ordinal();
        put(target, i + DONE, job.progress);
        put(target, i + TOTAL, job.duration);
        target[i + PAID] = job.prepaid.signum();
        put(target, i + EU, job.prepaid.signum() > 0 ? job.prepaid : job.nextPower());
        put(target, i + STARTUP, job.ignition);
        if (job.origin != null) {
            int[] pos = job.origin.position;
            target[i + ROUTE] = job.origin.known() ? 1 : 2;
            if (pos.length == 4) System.arraycopy(pos, 0, target, i + X, 4);
        }
        MegaProduct product = job.first();
        if (product != null) {
            if (product.item != null) {
                target[i + PRODUCT] = Item.func_150891_b(product.item.func_77973_b());
                target[i + DAMAGE] = product.item.func_77960_j();
            } else if (product.fluid != null) target[i + PRODUCT] = -1 - product.fluid.getFluidID();
            else {
                target[i + PRODUCT] = Integer.MIN_VALUE;
                put(target, i + OLD, product.aspect, 8);
            }
            put(target, i + REMAINING, job.state == MegaJob.State.COMPLETE ? product.initial : product.left);
        }
        if (job.beam != null) {
            target[i + RATE] = job.beam.rate;
            target[i + PARTICLE] = job.beam.particle + 1;
            put(target, i + FLUX, job.beam.remaining);
        }
    }

    private int[] snapshot() {
        ResearchHub.sync(machine);
        int[] next = new int[data.length];
        boolean enabled = machine.getBaseMetaTileEntity().isAllowedToWork();
        next[FLAGS] = (machine.mMachine ? 1 : 0) | (enabled ? 2 : 0);
        for (int i = 0; i < machine.maps.length && i < 64; i++) {
            if (ResearchHub.unlocked(machine, machine.maps[i])) next[ACCESS + i / 32] |= 1 << (i % 32);
        }
        put(next, DETAIL, machine.detail, TEXT);
        sources(next);
        next[STAGE] = focus.stage(machine);
        next[LIMIT] = machine.getMaxParallelRecipes();
        next[CEILING] = machine.upgrades.parallel();
        next[SPEED] = machine.upgrades.speed();
        next[PERCENT] = machine.upgrades.percent();
        next[LANES] = machine.upgrades.lanes();
        next[STEP] = machine.powerStep;
        String displayed = "";
        if (focus == machine.ordinary && next[STAGE] >= 0 && AssemblyWorks.selectable(machine.maps[next[STAGE]])) {
            if (!focus.lockedRecipe.isEmpty()) {
                displayed = focus.lockedRecipe;
                next[MODE] = -1;
                put(next, CHOICE, focus.lockedProduct, TEXT);
            } else if (!focus.choices.isEmpty()) {
                int size = focus.choices.size();
                choice = Math.floorMod(choice, size);
                displayed = new java.util.ArrayList<>(focus.choices.keySet()).get(choice);
                next[MODE] = size;
                put(next, CHOICE, (choice + 1) + "/" + size + " " + focus.choices.get(displayed), TEXT);
            }
        }
        if (!preview.equals(displayed) || wasLocked != (next[MODE] < 0)) {
            preview = displayed;
            wasLocked = next[MODE] < 0;
            quote = quote == Integer.MAX_VALUE ? 1 : quote + 1;
        }
        next[QUOTE] = quote;
        next[HATCH] = machine.hatchTier() + 1;
        next[STATUS] = (machine.mMachine && !enabled ? MegaJob.State.OFF : machine.status).ordinal();
        next[WAIT] = machine.waiting.ordinal();
        java.util.List<MegaJob> rows = machine.jobs.isEmpty() ? machine.recent : machine.jobs;
        next[COUNT] = rows.size();
        next[OCCUPIED] = machine.jobs.size();
        page = Math.min(page, lastPage());
        next[PAGE] = page;
        put(next, DRAW, machine.lastPower);
        for (int r = 0; r < VISIBLE && page * VISIBLE + r < rows.size(); r++) {
            row(next, ROWS + r * STRIDE, rows.get(page * VISIBLE + r));
        }
        System.arraycopy(faults.data, 0, next, FAULTS, FaultList.SIZE);
        return next;
    }

    private void send(ICrafting listener, int i, int value) {
        listener.func_71112_a(this, 2 * i, value & 65535);
        listener.func_71112_a(this, 2 * i + 1, value >>> 16);
    }
    @Override public void func_75132_a(ICrafting listener) {
        super.func_75132_a(listener);
        int[] next = snapshot();
        for (int i = 0; i < next.length; i++) if (next[i] != 0) send(listener, i, next[i]);
        System.arraycopy(next, 0, data, 0, next.length);
    }
    @Override public void func_75142_b() {
        super.func_75142_b();
        if (field_75149_d.isEmpty() || refresh-- > 0) return;
        refresh = 3;
        int[] next = snapshot();
        for (int i = 0; i < next.length; i++) if (next[i] != data[i]) {
            for (Object listener : field_75149_d) send((ICrafting) listener, i, next[i]);
            data[i] = next[i];
        }
    }
    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int id, int value) {
        int i = id / 2;
        if (i < 0 || i >= data.length) return;
        if (id % 2 == 0) { data[i] = value & 65535; return; }
        data[i] |= value << 16;
        if (i == FAULTS + FaultList.SIZE - 1 && data[i] != 0) {
            System.arraycopy(data, FAULTS, faults.data, 0, FaultList.SIZE);
            FaultOverlay.show(faults);
            feedback = System.currentTimeMillis() + 1600;
        }
    }
}
