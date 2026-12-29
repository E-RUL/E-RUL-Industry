package com.erul.industry;

import static com.erul.industry.MegaJob.State.*;
import static gregtech.api.util.GTRecipeConstants.*;

import com.erul.industry.MegaJob.State;
import com.erul.industry.MegaLayout.Kind;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gregtech.common.tileentities.machines.IDualInputInventory;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchSolidifier;
import gtnhlanth.api.recipe.LanthanidesRecipeMaps;
import gtnhlanth.common.hatch.MTEHatchInputBeamline;
import gtnhlanth.common.tileentity.recipe.beamline.TargetChamberMetadata;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** A tick-local scheduler. Only committed jobs cross a tick boundary. */
final class MegaCycle {
    private final MegaIndustry machine;
    private final UUID owner;
    private final long voltage;
    private int coilHeat = -1;
    private final int lanes, parallel, speed, percent;
    private final Set<Long> occupied = new HashSet<>();
    private final Set<MTEHatchInputBeamline> busy = new HashSet<>();
    private final ArrayDeque<Runnable> undoLocal = new ArrayDeque<>();
    private final ArrayDeque<FactoryCharge> pending = new ArrayDeque<>();
    private String detail = "";
    private boolean queriedManual;
    private BigInteger budget, spent = BigInteger.ZERO;
    private State waiting = IDLE;

    MegaCycle(MegaIndustry machine, UUID owner, long voltage) {
        this.machine = machine;
        this.owner = owner;
        this.voltage = voltage;
        budget = machine.cap(machine.powerStep);
        lanes = machine.upgrades.lanes();
        parallel = machine.getMaxParallelRecipes();
        speed = machine.upgrades.speed();
        percent = machine.upgrades.percent();
    }

    boolean space() { return machine.jobs.size() < lanes; }

    private void waitFor(State state) {
        if (waiting == IDLE || waiting == STOCK) waiting = state;
    }

    private void blocked(int stage, State state, String message) {
        if (waiting != IDLE && waiting != STOCK) return;
        waiting = state;
        detail = machine.stage(stage) + " · " + (message == null || message.isEmpty() ? MegaIndustry.reason(state) : message);
    }

    private boolean pay(BigInteger power, BigInteger startup) {
        BigInteger charge = power.add(startup);
        if (charge.signum() > 0 && !WirelessNetworkManager.addEUToGlobalEnergyMap(owner, charge.negate())) return false;
        budget = budget.subtract(power);
        spent = spent.add(charge);
        return true;
    }

    private void refund(MegaJob job) {
        BigInteger charge = job.power.add(BigInteger.valueOf(job.ignition)).add(job.prepaid);
        WirelessNetworkManager.addEUToGlobalEnergyMap(owner, charge);
        budget = budget.add(job.power);
        spent = spent.subtract(charge);
    }

    private MTEHatchInputBeamline beam(MegaJob.Beam need) {
        MTEHatchInputBeamline best = null;
        int highest = 0;
        for (MTEHatchInputBeamline input : machine.beams) {
            if (busy.contains(input) || !need.accepts(input)) continue;
            int rate = input.dataPacket.getContent().getRate();
            if (rate > highest) {
                best = input;
                highest = rate;
            }
        }
        return best;
    }

    void resume() {
        for (MegaJob job : machine.jobs) {
            occupied.add(job.key);
            if (job.completed()) continue;
            if (job.voltage > voltage) { job.state = VOLTAGE; continue; }
            // GTNH 2.9.3 checks only the current dimension and global bypass in this predicate.
            if (job.lowGravity && !MTEBasicMachine.isValidForLowGravity(null,
                    machine.getBaseMetaTileEntity().getWorld().field_73011_w.field_76574_g)) {
                job.state = GRAVITY;
                continue;
            }
            if (job.tool != null && !MegaChemistry.reserved(machine, job)) {
                job.state = AUXILIARY;
                blocked(job.stage, AUXILIARY, "大宗催化剂仓缺少 " + job.tool.func_82833_r());
                continue;
            }
            if (job.bio != null) {
                String reason = job.bio.problem(machine);
                if (reason != null) {
                    job.state = AUXILIARY;
                    blocked(job.stage, AUXILIARY, reason);
                    continue;
                }
            }
            BigInteger demand = job.nextPower();
            if (demand.compareTo(budget) > 0) { job.state = CAP; continue; }
            MTEHatchInputBeamline input = null;
            if (job.beam != null && job.beam.remaining != 0) {
                job.beam.rate = 0;
                input = beam(job.beam);
                if (input == null) { job.state = BEAM; continue; }
            }
            if (!pay(demand, BigInteger.ZERO)) { job.state = GRID; continue; }
            if (input != null) busy.add(input);
            job.advance(input);
        }
    }

    void orders() {
        for (IDualInputHatch hatch : machine.mDualInputHatches) {
            if (!(hatch instanceof FactoryPort) || !MegaIndustry.live(hatch)) continue;
            for (FactoryPort.Order order : ((FactoryPort) hatch).ready(machine.maps)) {
                if (!space()) return;
                int stage = Arrays.asList(machine.maps).indexOf(order.map());
                if (stage >= 0) start(stage, order.recipe(), hatch, order, null, null);
            }
        }
    }

    boolean hasManualInputs() {
        if (!machine.mInputBusses.isEmpty() || !machine.mInputHatches.isEmpty()) return true;
        for (IDualInputHatch h : machine.mDualInputHatches) if (!(h instanceof FactoryPort)) return true;
        return false;
    }

    boolean manual() {
        queriedManual = true;
        if (!machine.manualEnabled()) { waitFor(CHOOSE); return false; }
        machine.choices.clear();
        int before = machine.jobs.size();
        for (IDualInputHatch hatch : machine.mDualInputHatches) {
            if (!space()) break;
            if (hatch instanceof FactoryPort || !MegaIndustry.live(hatch)) continue;
            ItemStack[] common = hatch.getSharedItems();
            Iterator<? extends IDualInputInventory> inputs = hatch.inventories();
            while (space() && inputs.hasNext()) {
                IDualInputInventory inventory = inputs.next();
                if (inventory == null || inventory.isEmpty()) continue;
                ItemStack[] items = inventory.getItemInputs();
                if (items == null) items = new ItemStack[0];
                if (common != null && common.length != 0) {
                    int n = items.length;
                    items = Arrays.copyOf(items, n + common.length);
                    System.arraycopy(common, 0, items, n, common.length);
                }
                query(items, inventory.getFluidInputs());
            }
        }
        if (space() && (!machine.mInputBusses.isEmpty() || !machine.mInputHatches.isEmpty())) {
            List<ItemStack> items = machine.getStoredInputs();
            List<FluidStack> fluids = machine.getStoredFluids();
            if (machine.getRecipeMap() == RecipeMaps.fluidSolidifierRecipes) {
                for (MTEHatchInput hatch : machine.mInputHatches) {
                    if (!(hatch instanceof MTEHatchSolidifier) || !hatch.isValid() || hatch.getFluid() == null) continue;
                    MTEHatchSolidifier solidifier = (MTEHatchSolidifier) hatch;
                    List<ItemStack> local = new ArrayList<>(solidifier.getNonConsumableItems());
                    query(local.toArray(new ItemStack[0]), new FluidStack[]{hatch.getFluid()});
                }
            }
            if (space()) query(items.toArray(new ItemStack[0]), fluids.toArray(new FluidStack[0]));
        }
        return machine.jobs.size() > before;
    }

    private void query(ItemStack[] items, FluidStack[] fluids) {
        if (fluids == null) fluids = new FluidStack[0];
        if (items.length == 0 && fluids.length == 0) return;
        RecipeMap<?> map = machine.getRecipeMap();
        java.util.stream.Stream<GTRecipe> candidatesStream;
        if (EssentiaWorks.handles(map)) candidatesStream = EssentiaWorks.recipes(items);
        else {
            candidatesStream = map.findRecipeQuery().items(items).fluids(fluids)
                .specialSlot(machine.getControllerSlot()).voltage(Integer.MAX_VALUE).findAll();
            if (BioProcesses.lab(map)) candidatesStream = java.util.stream.Stream.concat(
                BioProcesses.laboratory(items, machine.getControllerSlot(), false), candidatesStream);
        }
        Iterator<GTRecipe> matches = candidatesStream.iterator();
        if (!matches.hasNext()) return;
        if (AssemblyWorks.selectable(map)) {
            java.util.Map<String, GTRecipe> candidates = new java.util.LinkedHashMap<>();
            matches.forEachRemaining(r -> {
                if (!AssemblyWorks.active(r) || r.mOutputs.length == 0 || r.mOutputs[0] == null) return;
                String key = RecipeIdentity.key(map, r);
                candidates.put(key, r);
                machine.choices.put(key, r.mOutputs[0].func_82833_r() + " ×" + r.mOutputs[0].field_77994_a);
            });
            if (!machine.lockedRecipe.isEmpty()) candidates.keySet().retainAll(java.util.Collections.singleton(machine.lockedRecipe));
            if (candidates.size() != 1) {
                blocked(machine.selected, CHOOSE, candidates.isEmpty() ? "锁定产物与投料不符" : "同料多解 · 在主控上方选方并锁定");
                return;
            }
            matches = candidates.values().iterator();
        }
        // Restore individual slots in reverse query order, including shared supplies seen by several inventories.
        for (ItemStack item : items) if (item != null) {
            int before = item.field_77994_a;
            undoLocal.push(() -> item.field_77994_a = before);
        }
        for (FluidStack fluid : fluids) if (fluid != null) {
            int before = fluid.amount;
            undoLocal.push(() -> fluid.amount = before);
        }
        while (space() && matches.hasNext()) start(machine.selected, matches.next(), null, null, items, fluids);
    }

    private State special(int stage, RecipeMap<?> map, GTRecipe recipe) {
        if (recipe.getMetadataOrDefault(ON_FIRE, false) || recipe.getMetadataOrDefault(EXPLODE, false)
                || recipe.getMetadataOrDefault(COMPRESSION_TIER, 0) > 0) return UNSUPPORTED;
        if (MegaJob.requiresLowGravity(recipe) && !MTEBasicMachine.isValidForLowGravity(recipe,
                machine.getBaseMetaTileEntity().getWorld().field_73011_w.field_76574_g)) return GRAVITY;
        boolean clean = recipe.mSpecialValue == -200 || recipe.mSpecialValue == -300 || recipe.getMetadataOrDefault(CLEANROOM, false);
        if (clean && machine.kind != Kind.STAR && machine.kind != Kind.WORKS) return CLEAN;
        int heat = recipe.getMetadataOrDefault(COIL_HEAT, 0);
        if (map == RecipeMaps.blastFurnaceRecipes || map == RecipeMaps.plasmaForgeRecipes)
            heat = Math.max(heat, recipe.mSpecialValue);
        if (heat > 0) {
            if (machine.kind != Kind.NIGHT && machine.kind != Kind.MATTER) return HEAT;
            // One cycle lasts one tick. A new order next tick sees any replaced coils.
            if (coilHeat < 0) coilHeat = Math.max(0, MegaShape.heat(machine));
            int usable = coilHeat;
            if (heat > usable) {
                if (waiting == IDLE || waiting == STOCK) blocked(stage, HEAT, usable + " K / 需 " + heat + " K");
                return HEAT;
            }
        }
        return null;
    }

    private int capacity(GTRecipe recipe, long ignition, long duration, BigInteger prepaid, BigInteger energy) {
        BigInteger available = WirelessNetworkManager.getUserEU(owner).subtract(BigInteger.valueOf(ignition));
        if (available.signum() <= 0) { waitFor(ignition > 0 ? IGNITION : GRID); return 0; }
        if (prepaid != null) {
            int count = MegaMath.fitEnergy(available, prepaid, 1, parallel);
            if (count <= 0) waitFor(prepaid.signum() <= 0 ? UNSUPPORTED : GRID);
            return count;
        }
        BigInteger room = available.min(budget);
        int count = energy == null ? MegaMath.fit(room, recipe.mEUt, recipe.mDuration, percent, duration, parallel)
            : MegaMath.fitEnergy(room, energy, duration, parallel);
        if (count == 0) waitFor(available.compareTo(budget) < 0 ? GRID : CAP);
        return count;
    }

    private void start(int stage, GTRecipe recipe, IDualInputHatch port, FactoryPort.Order order,
            ItemStack[] items, FluidStack[] fluids) {
        RecipeMap<?> map = machine.maps[stage];
        if (recipe == null || !recipe.mEnabled || recipe.mFakeRecipe || recipe.mEUt <= 0 || recipe.mDuration <= 0
                || recipe.getRecipeCategory() != null && recipe.getRecipeCategory().recipeMap != map) return;
        if (order == null && !hasMedia(recipe, fluids)) { waitFor(STOCK); return; }
        // The visible slot can shift when late recipes arrive. Lock by table identity, not by menu position.
        long key = MegaJob.key(MegaStages.keySlot(map), recipe);
        if (occupied.contains(key)) return;
        if (!ResearchHub.unlocked(machine, map)) {
            blocked(stage, RESEARCH, "请在天枢研发" + MegaStages.title(map));
            return;
        }
        // Cap and team efficiency only affect the bill. A single recipe must fit the installed hatch first.
        GTRecipe original = MegaChemistry.original(recipe);
        int required = Math.max(recipe.mEUt, original.mEUt);
        if (required > voltage) {
            if (waiting == IDLE || waiting == STOCK) blocked(stage, VOLTAGE, MegaIndustry.recipeVoltage(required));
            return;
        }
        State blocked = special(stage, map, original);
        if (blocked != null) { waitFor(blocked); return; }
        long ignition = map == RecipeMaps.fusionRecipes
            ? Math.max(0L, recipe.getMetadataOrDefault(FUSION_THRESHOLD, (long) recipe.mSpecialValue)) : 0;
        long duration = MegaMath.duration(recipe.mDuration, speed);
        BigInteger prepaid = map == StellarProcesses.mixer() ? StellarProcesses.mixerCost(recipe) : null;
        BigInteger energy = map == StellarProcesses.plasma() ? BigInteger.valueOf((long) recipe.mEUt * recipe.mDuration) : null;
        int max = MegaProduct.capacity(recipe, capacity(recipe, ignition, duration, prepaid, energy));
        if (max <= 0) return;
        int count = order != null ? order.available(max) : (int) recipe.maxParallelCalculatedByInputs(max, fluids, items);
        count = Math.min(max, count);
        if (count <= 0) { waitFor(STOCK); return; }
        if (port == null && !MegaProduct.routes(machine, recipe)) { waitFor(NEED_OUTPUT); return; }
        FactoryCharge extra = MegaStages.prepare(machine, map, recipe);
        if (extra == null) { blocked(stage, AUXILIARY, null); return; }
        count = Math.min(count, extra.available(count));
        if (count <= 0) { blocked(stage, AUXILIARY, extra.reason()); return; }
        MTEHatchInputBeamline input = null;
        MegaJob.Beam need = null;
        if (map == StellarProcesses.exposure()) {
            TargetChamberMetadata target = recipe.getMetadata(LanthanidesRecipeMaps.TARGET_CHAMBER_METADATA);
            if (target == null || target.amount <= 0) { waitFor(UNSUPPORTED); return; }
            if (target.focusItem != null && !hasMask(recipe, target.focusItem)) { waitFor(MASK); return; }
            need = new MegaJob.Beam(target);
            input = beam(need);
            if (input == null) { waitFor(BEAM); return; }
        }
        MegaJob.Origin origin = port == null ? null : MegaJob.Origin.capture(port);
        if (order != null && origin == null) { waitFor(ORIGIN); return; }
        BigInteger paid = prepaid == null ? BigInteger.ZERO : prepaid.multiply(BigInteger.valueOf(count));
        BigInteger total = prepaid != null ? BigInteger.ZERO : energy == null
            ? MegaMath.total(recipe.mEUt, recipe.mDuration, count, percent)
            : energy.multiply(BigInteger.valueOf(count));
        BigInteger power = MegaMath.plasmaPower(total, 1, duration);
        // Roll once before debiting anything. No recipe lookup, re-roll or secondary charge on reload.
        MegaJob job = new MegaJob(key, stage, count, recipe, power, ignition, duration, need, origin, paid, map);
        long remainder = total.remainder(BigInteger.valueOf(duration)).longValue();
        if (remainder > 0) job.highTicks = remainder;
        if (!pay(power, paid.add(BigInteger.valueOf(ignition)))) { waitFor(GRID); return; }
        boolean claimed = false;
        try {
            if (!extra.commit(count)) { blocked(stage, AUXILIARY, extra.reason()); return; }
            claimed = order != null ? order.claim(count) : recipe.isRecipeInputEqual(true, false, count, fluids, items);
        } finally {
            if (!claimed) {
                try { extra.rollback(); } finally { refund(job); }
            }
        }
        if (!claimed) { waitFor(STOCK); return; }
        job.advance(input);
        machine.jobs.add(job);
        if (order == null) pending.push(extra);
        else extra.finish();
        occupied.add(key);
        if (input != null) busy.add(input);
    }

    // GT's parallel calculation skips zero-amount fluids. Jingwei checks its own recorded selectors.
    private static boolean hasMedia(GTRecipe recipe, FluidStack[] supplied) {
        for (FluidStack needed : recipe.mFluidInputs) {
            if (needed == null || needed.amount != 0) continue;
            boolean present = false;
            for (FluidStack f : supplied) if (f != null && f.amount > 0 && f.isFluidEqual(needed)) {
                present = true;
                break;
            }
            if (!present) return false;
        }
        return true;
    }

    private static boolean hasMask(GTRecipe recipe, ItemStack mask) {
        for (ItemStack stack : recipe.mInputs) {
            if (stack != null && stack.field_77994_a >= 0 && GTUtility.areStacksEqual(stack, mask, !recipe.isNBTSensitive)) return true;
        }
        return false;
    }

    void commitManual() {
        while (!pending.isEmpty()) pending.removeLast().finish();
        undoLocal.clear();
    }

    // GT can reject a stocking hatch extraction in endRecipeProcessing after input simulation succeeded.
    void rollback(int start) {
        undoLocal.forEach(Runnable::run);
        if (machine.jobs.size() == start) return;
        while (machine.jobs.size() > start) {
            MegaJob job = machine.jobs.remove(machine.jobs.size() - 1);
            try { pending.pop().rollback(); } finally { refund(job); }
        }
        waiting = TRANSACTION;
        detail = "";
    }

    boolean finish() {
        boolean dirty = spent.signum() > 0;
        boolean first = true;
        boolean localFinished = false;
        MegaJob running = null;
        for (Iterator<MegaJob> it = machine.jobs.iterator(); it.hasNext();) {
            MegaJob job = it.next();
            if (job.state == RUNNING && running == null) running = job;
            if (job.completed()) {
                if (job.deliver(machine)) {
                    dirty = true;
                    if (job.origin == null) localFinished = true;
                    if (first) machine.recent.clear();
                    first = false;
                    machine.recent.add(job);
                    it.remove();
                    continue;
                }
            }
            if (job.state != RUNNING) waitFor(job.state);
        }
        // Preserve the explanation between the throttled ordinary-stock queries.
        if (!queriedManual && waiting == IDLE && hasManualInputs() && first
                && (machine.waiting == RESEARCH || machine.waiting == AUXILIARY || machine.waiting == CHOOSE
                    || machine.waiting == VOLTAGE || machine.waiting == HEAT)) {
            waiting = machine.waiting;
            detail = machine.detail;
        }
        machine.lastPower = spent;
        machine.waiting = waiting;
        machine.detail = detail;
        if (running != null) {
            dirty = true;
            machine.lEUt = -spent.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue();
            machine.mEfficiency = machine.mEfficiencyIncrease = 10000;
            machine.mMaxProgresstime = (int) Math.min(Integer.MAX_VALUE, running.duration);
            machine.mProgresstime = (int) Math.min(Integer.MAX_VALUE, running.progress);
            machine.status = RUNNING;
        } else if (queriedManual || !first || waiting != IDLE || !machine.jobs.isEmpty() || machine.status == RUNNING
                || machine.status == OFF || !hasManualInputs()) machine.status = waiting;
        if (dirty) machine.func_70296_d();
        return localFinished;
    }
}
