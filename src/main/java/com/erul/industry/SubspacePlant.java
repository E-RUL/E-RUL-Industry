package com.erul.industry;

import static com.erul.industry.ParticleRecipes.*;
import static com.erul.industry.PlantLayout.Kind.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;

import com.erul.industry.PlantLayout.Kind;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ListWidget;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;
import com.gtnewhorizons.modularui.common.widget.DynamicPositionedColumn;
import com.gtnewhorizons.modularui.common.widget.SlotWidget;
import com.gtnewhorizons.modularui.common.widget.TextWidget;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.VoidingMode;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchDynamo;
import gtnhlanth.common.hatch.MTEHatchInputBeamline;
import gtnhlanth.common.hatch.MTEHatchOutputBeamline;
import gtnhlanth.common.beamline.Particle;
import gregtech.api.util.GTUtility;
import static com.erul.industry.BeamTransport.YAZI;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

/** Four registered GT controllers. GT owns the hatches, progress, item outputs and ME transactions. */
public final class SubspacePlant extends IndustryController<SubspacePlant>
        implements ISurvivalConstructable {
    static final int UNIT = 1000, BUFFER = 2400 * UNIT, COLLECT_RATE = 3250;
    private static final int IDLE = 0, RELEASE = 1, GENERATE = 2;
    private final Kind kind;
    private int groups = PlantLayout.MIN_COMBS;
    private String status = "待机";
    private String lock = "";
    private int buffer, collected, sent;
    private final TransferMeter receipts = new TransferMeter(), consumed = new TransferMeter();
    private final List<VoidHatch> ports = new ArrayList<>();
    private final BeamTransport beam = new BeamTransport();
    private int legacyCredit;
    // Only new batches are provisional while GT commits its stocking hatches.
    private boolean processingInputs, newReaction, newBeam;
    private int chargedPsi = -1, chargedCredit;
    private int batchPsi;
    private Particle producing;
    private int beamCircuit, beamTicks, owed;
    private int[] axis;
    private int[] band;

    private MTEHatchDynamo generator;
    private long activeTick;
    // GT can reset progress on structural failure. Keep the paid branch and delivered ticks separately.
    private int branch, settledTicks, batchTicks = REACTION_TICKS;
    private int storedPsi;
    private boolean outputBlocked;
    private long capturedAt = -CYCLE, sentAt = -CYCLE;

    private int voidCapacity() { return kind == REACTOR ? 12_000 * UNIT : BUFFER; }
    private int psiCapacity() { return groups * FreeYazi.STORAGE_PER_COMB; }

    static void register() {
        for (Kind k : Kind.values()) {
            if (GregTechAPI.METATILEENTITIES[k.id] != null) throw new IllegalStateException("MTE occupied " + k.id);
            new SubspacePlant(k);
        }
    }
    static ItemStack controller(Kind kind) { return GregTechAPI.METATILEENTITIES[kind.id].getStackForm(1); }
    private SubspacePlant(Kind k) { super(k.id, "erulindustry." + k.key, k.title); kind = k; }
    private SubspacePlant(String name, Kind k) { super(name); kind = k; }
    @Override public SubspacePlant newMetaEntity(IGregTechTileEntity b) { return new SubspacePlant(mName, kind); }
    @Override public IStructureDefinition<SubspacePlant> getStructureDefinition() { return PlantStructure.Shape.DEFINITION; }
    @Override protected MultiblockTooltipBuilder createTooltip() { return PlantStructure.tooltip(kind); }
    @Override public ITexture[] getTexture(IGregTechTileEntity b, ForgeDirection side, ForgeDirection front,
            int color, boolean active, boolean redstone) {
        return new ITexture[]{side == front ? kind.front.texture(active) : PulseTile.casing};
    }
    @Override protected IAlignmentLimits getInitialAlignmentLimits() {
        return (f, r, m) -> f.offsetY == 0 && f != ForgeDirection.UNKNOWN && r.ordinal() == 0 && m.ordinal() == 0;
    }
    @Override public boolean getDefaultHasMaintenanceChecks() { return false; }
    @Override public boolean isCorrectMachinePart(ItemStack stack) { return true; }
    @Override public boolean supportsVoidProtection() { return true; }
    @Override public VoidingMode getVoidingMode() { return VoidingMode.VOID_NONE; }
    @Override public RecipeMap<?> getRecipeMap() {
        if (kind == REACTOR) return REACTIONS;
        if (kind == ACCELERATOR) return TARGETS;
        if (kind == SIPHON) return CAPTURE;
        return null;
    }
    @Override public void construct(ItemStack stack, boolean hints) {
        for (int z=0;z<kind.depth(PlantStructure.projection(stack, preview));z=PlantStructure.next(kind,z)) {
            buildPiece(PlantStructure.piece(kind,z), stack, hints,
                kind.width/2+kind.controlX(),kind.height-1-kind.controlY(),kind.controlZ()-z);
        }
    }
    @Override public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        int requested = PlantStructure.projection(stack, preview);
        if (mMachine && (kind != SIPHON || requested <= groups)) return -1;
        for (int z=0;z<kind.depth(requested);z=PlantStructure.next(kind,z)) {
            int built=survivalBuildPiece(PlantStructure.piece(kind,z),stack,kind.width/2+kind.controlX(),
                kind.height-1-kind.controlY(),kind.controlZ()-z,budget,env,false,false);
            if (built>=0) return built;
        }
        return -1;
    }

    long portCount(PlantStructure.Port port) {
        switch (port) {
            case BEAM_IN: return beam.inputs.size();
            case BEAM_OUT: return beam.outputs.size();
            default: return ports.size();
        }
    }

    boolean port(IGregTechTileEntity tile, PlantStructure.Port port) {
        if (tile == null || !port.matchesHatch(tile.getMetaTileEntity())) return false;
        MTEHatch part = (MTEHatch)tile.getMetaTileEntity();
        if (part instanceof VoidHatch) {
            VoidHatch hatch = (VoidHatch)part;
            if (!ports.contains(hatch)) ports.add(hatch);
            hatch.bind(this);
        } else if (part instanceof MTEHatchInputBeamline) {
            if (!beam.inputs.contains(part)) beam.inputs.add((MTEHatchInputBeamline)part);
        } else beam.addOutput((MTEHatchOutputBeamline)part);
        part.updateTexture(PulseTile.skin);
        return true;
    }
    @Override public void clearHatches() {
        super.clearHatches();
        if (ports!=null) ports.clear();
        if (beam!=null) beam.clear();
        generator=null;
    }
    @Override public boolean checkMachine(IGregTechTileEntity b, ItemStack s) {
        List<StructureError> errors = new ArrayList<>();
        checkMachine(b, s, errors);
        return errors.isEmpty();
    }
    @Override public void checkMachine(IGregTechTileEntity b, ItemStack s, List<StructureError> errors) {
        if (kind == SIPHON) groups = PlantStructure.combs(b);
        if (!PlantStructure.loaded(b, kind, groups)) {
            errors.add(StructureErrors.of("erulindustry.structure.unloaded"));
            return;
        }
        ports.clear(); beam.clear(); generator=null;
        for (int z=0;z<kind.depth(groups);z=PlantStructure.next(kind,z)) {
            if (!checkPiece(PlantStructure.piece(kind,z),kind.width/2+kind.controlX(),kind.height-1-kind.controlY(),
                    kind.controlZ()-z,errors)) return;
        }
        if (hasPort() && ports.isEmpty()) errors.add(StructureErrors.of(kind==DISH ? "erulindustry.structure.output" : "erulindustry.structure.input"));
        if (kind==DISH) axis=PlantStructure.position(b,kind,0,36,33);
        if (kind==REACTOR) axis=PlantStructure.position(b,kind,0,40,40);
        if (kind==SIPHON) {
            if (beam.outputs.isEmpty()) errors.add(StructureErrors.of("erulindustry.structure.beam"));
            band = FreeYazi.captureBand(PlantStructure.position(b, kind, -12, 3, 5),
                PlantStructure.position(b, kind, 12, 3, 5 + 8 * (groups - 1)));
        }
        if (kind == REACTOR) checkHatchMin(errors, InputHatch, 1);
        if (kind == REACTOR) {
            generator = singleDynamo();
            if (generator == null)
                errors.add(StructureErrors.of("erulindustry.structure.dynamo"));
            return;
        }
        if (kind == ACCELERATOR) {
            boolean legacyBatch = mOutputItems != null && mOutputItems.length > 0 && !mOutputBusses.isEmpty();
            if (mOutputHatches.isEmpty() && beam.outputs.isEmpty() && !legacyBatch)
                errors.add(StructureErrors.of("erulindustry.structure.target"));
        }
        List<MTEHatch> energy = getExoticAndNormalEnergyHatchList();
        if (energy.isEmpty()) errors.add(StructureErrors.missingHatch(Energy));
        else if (energy.stream().noneMatch(h -> h.mTier >= PulseTile.MIN_TIER))
            errors.add(StructureErrors.energyHatchTierTooLow(PulseTile.MIN_TIER));
    }

    boolean hasPort() { return kind == DISH || kind == REACTOR; }
    boolean accepts(VoidHatch hatch) {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        if (!hasPort() || hatch.output != (kind == DISH) || !isValid() || !mMachine || !b.isAllowedToWork()
                || !ports.contains(hatch) || !PlantStructure.loaded(b, kind, groups)) return false;
        if (!(hatch instanceof WirelessVoidHatch)) return true;
        IGregTechTileEntity tile = hatch.getBaseMetaTileEntity();
        return VoidEndpoint.installed(b) && VoidEndpoint.installed(tile)
            && VoidEndpoint.authorized(b.getOwnerUuid(), tile.getOwnerUuid());
    }
    private void transfer(long now) {
        for (VoidHatch hatch : ports) {
            if (!hatch.isValid() || !hatch.attachedTo(this) || !hatch.enabled()) continue;
            if (hatch instanceof WirelessVoidHatch && !accepts(hatch)) continue;
            int moved;
            if (kind == DISH) {
                moved = Math.min(buffer / UNIT, hatch.capacity() - hatch.stored);
                if (moved > 0) {
                    hatch.change(moved);
                    buffer -= moved * UNIT;
                }
                hatch.service(now);
            } else {
                hatch.service(now);
                moved = Math.min(hatch.stored, (voidCapacity() - buffer) / UNIT);
                if (moved > 0) {
                    hatch.change(-moved);
                    buffer += moved * UNIT;
                    receipts.record(now, moved);
                    if (buffer >= VOID_COST * UNIT) recipeCheckImmediately = true;
                }
            }
            if (moved > 0) func_70296_d();
        }
    }

    private void collectBeam() {
        int received = beam.collect();
        if (received <= 0) return;
        receipts.record(getBaseMetaTileEntity().getWorld().func_82737_E(), received);
        if (mMaxProgresstime == 0) recipeCheckImmediately = true;
        func_70296_d();
    }
    @Override protected void runMachine(IGregTechTileEntity b, long tick) {
        if (!b.isAllowedToWork() || !mMachine || hasPort() && axis==null || kind==SIPHON && band==null) return;
        if (!PlantStructure.loaded(b, kind, groups)) {
            status = "等待结构区块加载";
            return;
        }
        if (kind==DISH) collected=0;
        if (hasPort() && tick % VoidHatch.INTERVAL == 0) transfer(VoidHatch.serverTick(b));
        if (kind == ACCELERATOR && beam.stock < BeamTransport.CAPACITY) collectBeam();
        long now = b.getWorld().func_82737_E();
        if (kind == SIPHON && tick % 5 == 0 && storedPsi > 0 && (now < sentAt || now - sentAt >= CYCLE)) {
            int amount = Math.min(storedPsi, FreeYazi.rate(groups));
            int delivered = beam.send(YAZI, amount, 1000);
            outputBlocked = delivered < amount;
            if (delivered > 0) {
                sent = delivered;
                sentAt = now;
                storedPsi -= delivered;
                recipeCheckImmediately = true;
                func_70296_d();
            }
        }
        super.runMachine(b, tick);
        if (kind == REACTOR) {
            if (branch != IDLE && tick % 4 == 0) sendProgress();
        } else if (kind != DISH && activeTick > 0 && now - activeTick < 10 && tick % 10 == 0)
            PlantSignal.send(b,kind,groups,branch,settledTicks);
    }

    @Override protected boolean shouldCheckRecipeThisTick(long tick) {
        // Ambient stock and a clearing pipe are not GT inventory changes.
        return (kind == DISH && tick % 5 == 0) || (kind == SIPHON && tick % CYCLE == 0) || (kind == ACCELERATOR && tick % 5 == 0)
            || super.shouldCheckRecipeThisTick(tick);
    }

    private boolean powered(long cost) {
        for (MTEHatch hatch : getExoticAndNormalEnergyHatchList()) {
            if (hatch.isValid()) cost -= hatch.getBaseMetaTileEntity().getStoredEU();
            if (cost <= 0) return true;
        }
        return false;
    }
    private CheckRecipeResult waitFor(String message, CheckRecipeResult result) {
        lEUt = 0;
        status = message;
        return result;
    }
    private CheckRecipeResult start(int ticks, long eu, String message) {
        mMaxProgresstime = ticks;
        mEfficiency = mEfficiencyIncrease = 10000;
        lEUt = eu;
        status = message;
        return eu > 0 ? GENERATING : SUCCESSFUL;
    }
    @Override public CheckRecipeResult checkProcessing() {
        if (!getBaseMetaTileEntity().isAllowedToWork() || mMaxProgresstime > 0) return NO_RECIPE;
        switch (kind) {
            case DISH:
                if (target() == null) return waitFor("寻找活动裂隙", NO_RECIPE);
                if (buffer == BUFFER) return waitFor("缓存已满，检查虚能输出仓和连接", NO_RECIPE);
                if (!powered(COLLECT_EU)) return waitFor("供电不足", insufficientPower(COLLECT_EU));
                return start(CYCLE, -COLLECT_EU, "锁定裂隙");
            case REACTOR: return startReaction();
            case SIPHON:
                if (psiCapacity() - storedPsi < groups) return waitFor("缓存已满，等待束流输出", NO_RECIPE);
                if (!hasBundle()) return waitFor("自由亚子不足", NO_RECIPE);
                if (!powered(groups * COMB_EU)) return waitFor("供电不足", insufficientPower(groups * COMB_EU));
                return start(CYCLE, -groups * COMB_EU, "虹吸中");
            case ACCELERATOR: return startTarget();
            default: return NO_RECIPE;
        }
    }
    @Override public boolean onRunningTick(ItemStack stack) {
        if (!getBaseMetaTileEntity().isAllowedToWork()) return false;
        boolean progressed=processTick(stack);
        if (progressed) activeTick=getBaseMetaTileEntity().getWorld().func_82737_E();
        return progressed;
    }
    private boolean processTick(ItemStack stack) {
        if (kind == REACTOR) return react();
        if (kind == SIPHON && lEUt != -groups * COMB_EU) {
            // An expanded comb must pay for a full cycle at the new size.
            mProgresstime = 0;
            lEUt = -groups * COMB_EU;
        }
        if (producing != null && beamTicks == CYCLE) return emit(stack);
        if (!powered(getActualEnergyUsage())) {
            status = "供电不足，暂停";
            return false;
        }
        if (kind == DISH) return collect(stack);
        if (kind == SIPHON) return siphon(stack);
        if (producing!=null) return emit(stack);
        if (mProgresstime + 1 >= mMaxProgresstime && mOutputFluids != null && mOutputFluids.length > 0
                && (mOutputHatches.isEmpty() || !canOutputAll(mOutputFluids))) {
            status = "等待熔融金属输出";
            return false;
        }
        if (mProgresstime + 1 >= mMaxProgresstime && mOutputItems != null && mOutputItems.length > 0 && (mOutputBusses.isEmpty() || !canOutputAll(mOutputItems))) {
            status = "等待输出总线";
            return false;
        }
        status = "粒子加速中";
        return super.onRunningTick(stack);
    }

    private long distanceSquared(IGregTechTileEntity b, RiftLedger.Rift r) {
        long dx = (long)r.x-axis[0], dy = (long)r.y-axis[1], dz = (long)r.z-axis[2];
        long d2 = dx*dx + dy*dy + dz*dz;
        if (d2 > 640*640) return Long.MAX_VALUE;
        ForgeDirection f = b.getFrontFacing();
        long forward = dx*f.offsetX + dz*f.offsetZ;
        if (forward <= 0 || forward < Math.abs(dx*f.offsetZ - dz*f.offsetX)) return Long.MAX_VALUE;
        return d2;
    }
    private RiftLedger.Rift target() {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        World world = b.getWorld();
        RiftLedger ledger = RiftLedger.get(world);
        RiftLedger.Rift best = null;
        long nearest = Long.MAX_VALUE;
        for (RiftLedger.Rift r : ledger.records) {
            if (r.dimension != world.field_73011_w.field_76574_g || r.escapeLimit() <= 0) continue;
            long d2 = distanceSquared(b, r);
            if (d2 == Long.MAX_VALUE || !ledger.openingLoaded(world, r)) continue;
            if (r.id.equals(lock)) return r;
            if (d2 < nearest) {
                nearest = d2;
                best = r;
            }
        }
        lock = best == null ? "" : best.id;
        return best;
    }
    private boolean collect(ItemStack stack) {
        RiftLedger.Rift r = target();
        if (r == null) {
            status = "寻找活动裂隙";
            return false;
        }
        if (buffer == BUFFER || r.remainingEscape() == 0) {
            status = buffer == BUFFER ? "缓存已满，检查虚能输出仓和连接" : "共享逸出额度已用尽";
            return false;
        }
        if (!super.onRunningTick(stack)) return false;
        RiftLedger ledger = RiftLedger.get(getBaseMetaTileEntity().getWorld());
        collected = (int)ledger.claimEscape(r.id, Math.min(COLLECT_RATE, BUFFER - buffer));
        buffer += collected;
        receipts.record(getBaseMetaTileEntity().getWorld().func_82737_E(), collected);
        PlantSignal.capture(getBaseMetaTileEntity(), r, collected);
        status = "捕捉中";
        return true;
    }

    private CheckRecipeResult startReaction() {
        if (branch == IDLE) {
            if (buffer < VOID_COST * UNIT) return waitFor("虚能不足", NO_RECIPE);
            FluidStack[] fluids = getStoredFluids().toArray(new FluidStack[0]);
            if (!reaction.mEnabled || !reaction.isRecipeInputEqual(true, false, 1, fluids, new ItemStack[0]))
                return waitFor("氢气不足", NO_RECIPE);
            updateSlots();
            buffer -= VOID_COST * UNIT;
            newReaction = processingInputs;
            branch = getBaseMetaTileEntity().getWorld().field_73012_v.nextInt(5) == 0 ? GENERATE : RELEASE;
            settledTicks = 0;
            batchTicks = REACTION_TICKS;
            func_70296_d();
        }
        mProgresstime = settledTicks;
        if (branch == GENERATE) return start(batchTicks, GENERATE_EU, "发电中");
        return start(batchTicks, 0, "凝聚自由亚子");
    }
    private MTEHatchDynamo singleDynamo() {
        java.util.Set<MTEHatch> outputs = new java.util.LinkedHashSet<>(mDynamoHatches);
        outputs.addAll(mExoticDynamoHatches);
        if (outputs.size() != 1) return null;
        MTEHatch output = outputs.iterator().next();
        if (!(output instanceof MTEHatchDynamo) || output.mTier < PulseTile.MIN_TIER) return null;
        MTEHatchDynamo hatch = (MTEHatchDynamo)output;
        return hatch.maxEUOutput() >= GENERATE_EU && hatch.maxAmperesOut() > 0 ? hatch : null;
    }

    private boolean generate() {
        if (generator == null || !generator.isValid()) return false;
        IGregTechTileEntity tile = generator.getBaseMetaTileEntity();
        if (tile.getMetaTileEntity() != generator || tile.getEUCapacity() - tile.getStoredEU() < GENERATE_EU)
            return false;
        // Both wireless transmitters deposit the buffer into their owner's account in onPreTick.
        if (generator instanceof tectech.thing.metaTileEntity.hatch.MTEHatchWirelessDynamoMulti
                && tile.getOwnerUuid() == null) return false;
        return tile.increaseStoredEnergyUnits(GENERATE_EU, false);
    }
    private void sendProgress() {
        PlantSignal.send(getBaseMetaTileEntity(), kind, groups, branch, settledTicks * REACTION_TICKS / batchTicks);
    }

    private boolean react() {
        if (branch == IDLE) return false;
        if (branch == GENERATE) {
            // The base implementation advances even when a dynamo refuses output. Count accepted ticks only.
            if (!generate()) {
                status = "发电仓空间不足，暂停";
                return false;
            }
            status = "发电中";
        } else {
            status = "凝聚自由亚子";
            if (settledTicks + 1 == batchTicks) {
                IGregTechTileEntity b = getBaseMetaTileEntity();
                FreeYazi.get(b.getWorld()).plume(axis[0]>>4,axis[2]>>4, batchTicks == CYCLE ? 12_000 : YAZI_YIELD);
            }
        }
        if (++settledTicks == batchTicks) {
            sendProgress();
            settledTicks = 0;
            branch = IDLE;
        }
        func_70296_d();
        return true;
    }

    private boolean hasBundle() {
        if (band == null) return false;
        FreeYazi field = FreeYazi.get(getBaseMetaTileEntity().getWorld());
        return field.inRange(band, FreeYazi.POINTS_PER_BUNDLE) == FreeYazi.POINTS_PER_BUNDLE;
    }

    private boolean siphon(ItemStack stack) {
        int room = psiCapacity() - storedPsi;
        if (room < groups) {
            status = "缓存已满，等待束流输出";
            return false;
        }
        boolean finishing = mProgresstime + 1 >= mMaxProgresstime;
        if (finishing && !hasBundle()) {
            status = "自由亚子不足";
            return false;
        }
        if (!super.onRunningTick(stack)) return false;
        status = "虹吸中";
        if (finishing) {
            World world = getBaseMetaTileEntity().getWorld();
            collected = FreeYazi.get(world).capture(band, groups, room);
            storedPsi += collected;
            capturedAt = world.func_82737_E();
            func_70296_d();
        }
        return true;
    }

    private CheckRecipeResult startTarget() {
        if (producing!=null) return resumeBeam();
        ItemStack[] items=getStoredInputs().toArray(new ItemStack[0]);
        FluidStack[] fluids=getStoredFluids().toArray(new FluidStack[0]);
        int circuit=-1;
        for (ItemStack item:items) {
            if (item==null || !GTUtility.isAnyIntegratedCircuit(item)) continue;
            if (circuit>=0 && circuit!=item.func_77960_j()) return waitFor("请只放一种能级电路",NO_RECIPE);
            circuit=item.func_77960_j();
        }
        if (circuit>=0) {
            for (BeamRecipe choice:beams) {
                GTRecipe r=choice.recipe;
                if (choice.circuit!=circuit || !r.mEnabled || !r.isRecipeInputEqual(false,false,1,fluids,items)) continue;
                if (!beam.ready(choice.particle)) return waitFor("请接通束流输出仓与下游",NO_RECIPE);
                if (!powered(r.mEUt)) return waitFor("供电不足",insufficientPower(r.mEUt));
                if (!r.isRecipeInputEqual(true,false,1,fluids,items)) return NO_RECIPE;
                updateSlots();
                newBeam = processingInputs;
                producing=choice.particle;
                beamCircuit=circuit; beamTicks=0; owed=RATE;
                func_70296_d();
                return resumeBeam();
            }
            return waitFor("等待靶材",NO_RECIPE);
        }
        for (GTRecipe r : metals) {
            if (!r.mEnabled || !r.isRecipeInputEqual(false,false,1,fluids,items)) continue;
            if (mOutputHatches.isEmpty() || !canOutputAll(r.mFluidOutputs)) return waitFor("等待熔融金属输出",FLUID_OUTPUT_FULL);
            if (!powered(r.mEUt)) return waitFor("供电不足",insufficientPower(r.mEUt));
            return startMetal(r, fluids, items);
        }
        return waitFor("等待靶材",NO_RECIPE);
    }

    private CheckRecipeResult startMetal(GTRecipe r, FluidStack[] fluids, ItemStack[] items) {
        boolean legacy = r == hes || r == aus;
        int credit = legacy ? Math.min(legacyCredit, r.mSpecialValue) : 0;
        int required = r.mSpecialValue - credit;
        if (beam.stock < required) collectBeam();
        int psi = Math.min(beam.stock, required);
        int missing = required - psi;
        if (missing > 0 && (!legacy || legacyFluid(fluids, missing, false) < missing))
            return waitFor("等待束缚态亚子束流 · 缺 " + missing + " Ψ", NO_RECIPE);

        // GT verifies both melts before mutating any stacks, including split and ME inputs.
        if (!r.isRecipeInputEqual(true, false, 1, fluids, items)) return NO_RECIPE;
        if (missing > 0) legacyFluid(fluids, missing, true);
        beam.stock -= psi;
        legacyCredit -= credit;
        batchPsi = r.mSpecialValue;
        if (processingInputs) {
            chargedPsi = psi;
            chargedCredit = credit;
        } else consumed.record(getBaseMetaTileEntity().getWorld().func_82737_E(), psi);
        updateSlots();
        mOutputFluids = new FluidStack[]{r.mFluidOutputs[0].copy()};
        func_70296_d();
        return start(r.mDuration, -r.mEUt, "粒子加速中");
    }

    private static int legacyFluid(FluidStack[] fluids, int needed, boolean consume) {
        int taken = 0;
        for (FluidStack fluid : fluids) {
            if (fluid == null || fluid.getFluid() != Industry.BOUND_YAZI || fluid.amount <= 0) continue;
            int amount = Math.min(fluid.amount, needed - taken);
            if (consume) fluid.amount -= amount;
            taken += amount;
            if (taken == needed) break;
        }
        return taken;
    }

    @Override public void startRecipeProcessing() {
        super.startRecipeProcessing();
        processingInputs = true;
    }

    @Override public void endRecipeProcessing() {
        super.endRecipeProcessing();
        processingInputs = false;
        if (chargedPsi < 0 && !newReaction && !newBeam) return;
        if (!checkRecipeResult.wasSuccessful() || mMaxProgresstime <= 0) {
            if (mMaxProgresstime > 0) stopMachine(ShutDownReasonRegistry.CRITICAL_NONE);
            if (newReaction) {
                buffer += VOID_COST * UNIT;
                branch = IDLE;
                settledTicks = 0;
            }
            if (newBeam) {
                producing = null;
                beamTicks = owed = 0;
            }
            if (chargedPsi >= 0) {
                beam.stock += chargedPsi;
                legacyCredit += chargedCredit;
                batchPsi = 0;
            }
            status = "输入扣取失败，等待重试";
            func_70296_d();
        } else if (chargedPsi > 0) {
            consumed.record(getBaseMetaTileEntity().getWorld().func_82737_E(), chargedPsi);
        }
        newReaction = newBeam = false;
        chargedPsi = -1;
        chargedCredit = 0;
    }

    // GT clears progress and outputs on shutdown. Preserve only committed metal batches,
    // using GT's existing NBT and completion path so a resumed batch never pays twice.
    @Override public void stopMachine(ShutDownReason reason) {
        if (kind != ACCELERATOR || chargedPsi >= 0 || mMaxProgresstime <= 0
                || mOutputFluids == null || mOutputFluids.length == 0 || mOutputFluids[0] == null) {
            super.stopMachine(reason);
            return;
        }
        FluidStack[] paid = mOutputFluids;
        int elapsed = mProgresstime, duration = mMaxProgresstime;
        long eu = lEUt;
        super.stopMachine(reason);
        mOutputFluids = paid;
        mProgresstime = elapsed;
        start(duration, eu, "粒子加速暂停");
    }

    private CheckRecipeResult resumeBeam() {
        mProgresstime=Math.min(beamTicks, CYCLE - 1);
        return start(CYCLE,-GENERATE_EU,"粒子加速中");
    }
    private boolean emit(ItemStack stack) {
        if (!beam.ready(producing)) { status="束流输出受阻"; return false; }
        status = "粒子加速中";
        if (beamTicks < CYCLE) {
            if (!super.onRunningTick(stack)) return false;
            if (++beamTicks < CYCLE) return true;
        }
        int delivered = beam.send(producing, owed, ENERGIES[beamCircuit - 1]);
        owed -= delivered;
        func_70296_d();
        if (owed > 0) {
            status = "束流输出受阻";
            return false;
        }
        producing = null;
        beamTicks = 0;
        return true;
    }

    @Override protected String shortStatus() {
        if (!mMachine) return "结构未成型";
        if (!getBaseMetaTileEntity().isAllowedToWork()) return "已停机";
        return status;
    }

    private String report() { return String.join("\n", consoleLines()); }

    String[] consoleLines() {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        if (b == null || !b.isServerSide()) return new String[0];
        World world = b.getWorld();
        long now = world.func_82737_E();
        boolean running = mMachine && b.isAllowedToWork();
        boolean active = running && activeTick > 0 && now - activeTick <= 1;
        List<String> lines = new ArrayList<>();
        lines.add(shortStatus());
        if (kind != REACTOR && mMaxProgresstime > 0)
            lines.add("进度 " + mProgresstime + "/" + mMaxProgresstime + " t · " + (active ? getActualEnergyUsage() : 0) + " EU/t");
        if (hasPort()) {
            lines.add("虚能 " + buffer / UNIT + "/" + voidCapacity() / UNIT + " · 余 " + buffer % UNIT + " 点");
            int stored = 0, capacity = 0, rate = 0, recent = 0;
            long tick = VoidHatch.serverTick(b);
            for (VoidHatch hatch : ports) {
                if (!hatch.isValid() || !hatch.attachedTo(this)) continue;
                stored += hatch.stored;
                capacity += hatch.capacity();
                rate += hatch.traffic.total(tick);
                recent += hatch.traffic.recent(tick, VoidHatch.INTERVAL);
            }
            lines.add((kind == DISH ? "输出仓 " : "输入仓 ") + stored + "/" + capacity + " 虚能");
            if (kind == DISH) lines.add("送出 " + recent + " 虚能/5t · " + rate + " 虚能/s");
            else lines.add("入堆 " + receipts.total(tick) + " 虚能/s · 满载需 " + VOID_COST * CYCLE / REACTION_TICKS + "/s");
        }
        if (kind == DISH) {
            lines.add("捕捉 " + (active ? collected : 0) + " 点/t · " + receipts.total(now) + " 点/s");
            lines.add("单机上限 " + COLLECT_RATE * CYCLE / UNIT + " 虚能/s");
            RiftLedger.Rift r = lock.isEmpty() ? null : RiftLedger.get(world).byId(lock);
            if (r == null) lines.add("未锁定裂隙");
            else {
                lines.add("锁定 D" + r.dimension + " · " + r.x + ", " + r.y + ", " + r.z);
                lines.add("稳定度 " + r.stability() * 100 / RiftLedger.LIMIT + "% · 供能稳定器 " + r.power);
                lines.add("共享逸出余量 " + r.remainingEscape() + "/" + r.escapeLimit() + " 点/t");
                if (r.terminal) lines.add("§c裂隙已失稳");
                else if (r.closing > 0) lines.add("裂隙正在闭合");
                else if (r.escapeLimit() == 0) lines.add("等待裂隙恢复活动");
                else if (r.power == 0) lines.add("§c失稳警报 · 稳定器断供，预计剩余 " + r.collapseTicks() + " t");
            }
        } else if (kind == REACTOR) {
            lines.add("反应 " + settledTicks + "/" + (branch == IDLE ? REACTION_TICKS : batchTicks) + " t");
            lines.add("每批 " + VOID_COST + " 虚能 · 2,000,000 L 氢气");
            if (branch == GENERATE) lines.add("发电 " + (active && "发电中".equals(status) ? GENERATE_EU : 0) + " EU/t");
            else if (branch == RELEASE) lines.add("本批释放 " + (batchTicks == CYCLE ? 12_000 : YAZI_YIELD) + " 点自由亚子");
            else lines.add("自由亚子 " + YAZI_YIELD + " 点/批 · 80%");
        } else if (kind == SIPHON) {
            lines.add(groups + " 组 · " + storedPsi + "/" + psiCapacity() + " Ψ");
            lines.add("吸取上限 " + groups * FreeYazi.POINTS_PER_COMB + " 点/s · 每 8 点产 " + groups + " Ψ");
            lines.add("产能上限 " + FreeYazi.rate(groups) + " Ψ/s");
            lines.add("采集 " + (running && now - capturedAt < CYCLE ? collected : 0)
                + " · 输出 " + (running && now - sentAt < CYCLE ? sent : 0) + " Ψ/s");
            if (mMachine && band != null) lines.add("外扩 " + FreeYazi.RANGE + " 区块 · 自由亚子 "
                + FreeYazi.get(world).inRange(band, Long.MAX_VALUE) + " 点");
            if (outputBlocked && storedPsi > 0) lines.add("束流受阻 · 检查连接、过滤与下游余量");
        } else {
            lines.add("束缚态亚子 " + beam.stock + "/" + BeamTransport.CAPACITY + " Ψ");
            lines.add("入库 " + receipts.total(now) + " · 实耗 " + consumed.total(now) + " Ψ/s");
            if (legacyCredit > 0) lines.add("哈尔、奥斯旧库存抵扣 " + legacyCredit + " Ψ");
            if (mOutputFluids != null && mOutputFluids.length > 0 && mOutputFluids[0] != null) {
                lines.add(mOutputFluids[0].getLocalizedName() + " · " + mOutputFluids[0].amount + " L");
                if (batchPsi > 0 && mMaxProgresstime > 0)
                    lines.add("每批 " + batchPsi + " Ψ · 满载需 " + (long)batchPsi * CYCLE / mMaxProgresstime + " Ψ/s");
            }
            if (producing != null) {
                lines.add(producing.getLocalisedName() + " · " + ENERGIES[beamCircuit - 1] + " keV");
                lines.add(RATE + "/s · 聚焦 100% · 待发送 " + owed);
            }
        }
        return lines.toArray(new String[0]);
    }

    @Override protected MTEMultiBlockBaseGui<?> getGui() {
        return new MTEMultiBlockBaseGui<SubspacePlant>(this) {
            @Override protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel panel) {
                ListWidget<IWidget, ?> terminal = super.createTerminalTextWidget(sync, panel);
                StringSyncValue readings = new StringSyncValue(multiblock::report);
                sync.syncValue("erulPlant", readings);
                terminal.addChild(IKey.dynamic(readings::getStringValue).asWidget().color(0xffa6edff).widthRel(1), 0);
                return terminal;
            }
        };
    }

    @Override protected void drawTexts(DynamicPositionedColumn column, SlotWidget slot) {
        column.widget(TextWidget.dynamicString(this::report).setSynced(true));
        super.drawTexts(column, slot);
    }
    @Override public String[] getInfoData() {
        List<String> lines = new ArrayList<>(Arrays.asList(super.getInfoData()));
        lines.addAll(Arrays.asList(consoleLines()));
        return lines.toArray(new String[0]);
    }
    @Override public void saveNBTData(NBTTagCompound n) {
        super.saveNBTData(n);
        if (kind==ACCELERATOR) {
            n.func_74768_a("boundStock",beam.stock);
            n.func_74768_a("legacyCredit", legacyCredit);
            n.func_74768_a("batchPsi", batchPsi);
            if (producing!=null) {
                n.func_74768_a("beamId",producing.getId());
                n.func_74768_a("beamCircuit",beamCircuit);
                n.func_74768_a("beamTicks",beamTicks);
                n.func_74768_a("owed",owed);
            } else n.func_82580_o("owed");
        }
        if (kind == SIPHON) {
            n.func_74768_a("siphonPsi", storedPsi);
            n.func_74772_a("siphonSentAt", sentAt);
        }
        if (hasPort()) n.func_74768_a("voidPoints", buffer);
        if (kind == DISH) n.func_74778_a("riftLock", lock);
        if (kind == REACTOR) {
            n.func_74768_a("reactionBranch", branch);
            n.func_74768_a("reactionTicks", batchTicks);
            n.func_74768_a("settledTicks", settledTicks);
        }
    }
    @Override public void loadNBTData(NBTTagCompound n) {
        super.loadNBTData(n);
        if (kind==ACCELERATOR) {
            // 0.19.x mixed genuine beam pulses with retired fluid in boundStock.
            int saved = Math.max(0, Math.min(BeamTransport.CAPACITY, n.func_74762_e("boundStock")));
            boolean split = n.func_74764_b("legacyCredit");
            beam.stock = split ? saved : 0;
            legacyCredit = split ? Math.max(0, Math.min(BeamTransport.CAPACITY, n.func_74762_e("legacyCredit"))) : saved;
            batchPsi = Math.max(0, n.func_74762_e("batchPsi"));
            producing = null;
            int id=n.func_74762_e("beamId");
            beamCircuit=n.func_74762_e("beamCircuit");
            beamTicks=n.func_74762_e("beamTicks");
            owed=n.func_74762_e("owed");
            if (id>=0 && id<21 && beamCircuit>=1 && beamCircuit<=ENERGIES.length && beamTicks>=0 && beamTicks<=CYCLE
                    && owed>0 && owed<=RATE) producing=Particle.getParticleFromId(id);
        }
        // Retain overflow after down-sizing. It can drain, but blocks further collection.
        if (kind == SIPHON) {
            storedPsi = Math.max(0, n.func_74762_e("siphonPsi"));
            sentAt = n.func_74764_b("siphonSentAt") ? n.func_74763_f("siphonSentAt") : -CYCLE;
        }
        if (hasPort()) buffer = Math.max(0, Math.min(voidCapacity(), n.func_74762_e("voidPoints")));
        if (kind == DISH) lock = n.func_74779_i("riftLock");
        if (kind == REACTOR) {
            // Pre-0.15.2 paid batches finish at their original yield and duration.
            batchTicks = n.func_74762_e("reactionTicks") == REACTION_TICKS ? REACTION_TICKS : CYCLE;
            branch = n.func_74762_e("reactionBranch");
            settledTicks = n.func_74762_e("settledTicks");
            if ((branch != RELEASE && branch != GENERATE) || settledTicks < 0 || settledTicks >= batchTicks) {
                branch = settledTicks = mProgresstime = mMaxProgresstime = 0;
                lEUt = 0;
            } else {
                mProgresstime = settledTicks;
                mMaxProgresstime = batchTicks;
                lEUt = branch == GENERATE ? GENERATE_EU : 0;
            }
        }
    }
}
