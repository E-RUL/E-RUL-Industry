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
        implements ISurvivalConstructable, gregtech.api.interfaces.INEIPreviewModifier {
    static final int UNIT = 1000, BUFFER = 2400 * UNIT, COLLECT_RATE = 3250;
    private static final int IDLE = 0, RELEASE = 1, GENERATE = 2;
    private final Kind kind;
    private int groups = PlantLayout.MIN_COMBS;
    private String status = "待机";
    private String lock = "", coordinates = "";
    private int buffer, collected, sent, lastRate;
    private final List<VoidHatch> ports = new ArrayList<>();
    private final BeamTransport beam = new BeamTransport();
    private Particle producing;
    private int beamCircuit, beamTicks, owed;
    private int[] axis;
    private int[] band;
    boolean preview;
    private MTEHatchDynamo generator;

    @Override public void onPreviewConstruct(ItemStack trigger) { preview = true; }
    @Override public void onPreviewStructureComplete(ItemStack trigger) { preview = false; }
    private long activeTick;
    // GT can reset progress on structural failure. Keep the paid branch and delivered ticks separately.
    private int branch, settledTicks, batchTicks = REACTION_TICKS;
    private int storedPsi;
    private long capturedAt = -CYCLE, sentAt = -CYCLE;

    private int voidCapacity() { return kind == REACTOR ? 12_000 * UNIT : BUFFER; }
    private int psiCapacity() { return groups * 4000; }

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
            band=captureBand(b);
        }
        if (kind == REACTOR) checkHatchMin(errors, InputHatch, 1);
        if (kind == REACTOR) {
            generator = singleDynamo();
            if (generator == null)
                errors.add(StructureErrors.of("erulindustry.structure.dynamo"));
            return;
        }
        if (kind == ACCELERATOR) {
            checkHatchMin(errors, InputBus, 1);
            if (mOutputBusses.isEmpty() && beam.outputs.isEmpty()) errors.add(StructureErrors.of("erulindustry.structure.target"));
        }
        List<MTEHatch> energy = getExoticAndNormalEnergyHatchList();
        if (energy.isEmpty()) errors.add(StructureErrors.missingHatch(Energy));
        else if (energy.stream().noneMatch(h -> h.mTier >= PulseTile.MIN_TIER))
            errors.add(StructureErrors.energyHatchTierTooLow(PulseTile.MIN_TIER));
    }

    boolean hasPort() { return kind == DISH || kind == REACTOR; }
    boolean accepts(VoidHatch hatch) {
        IGregTechTileEntity b=getBaseMetaTileEntity();
        return kind==REACTOR && isValid() && mMachine && b.isAllowedToWork() && ports.contains(hatch)
            && PlantStructure.loaded(b,kind,groups);
    }
    private void transfer() {
        sent=0;
        for (VoidHatch hatch:ports) {
            if (!hatch.isValid()) continue;
            int moved;
            if (kind==DISH) {
                moved=Math.min(buffer/UNIT,VoidHatch.CAPACITY-hatch.stored);
                if (moved>0) { hatch.change(moved); buffer-=moved*UNIT; }
                int delivered=SpatialPipe.deliver(hatch.getBaseMetaTileEntity(),hatch.stored);
                if (delivered>0) { hatch.change(-delivered); sent+=delivered; }
            } else {
                moved=Math.min(hatch.stored,(voidCapacity()-buffer)/UNIT);
                if (moved>0) {
                    hatch.change(-moved);
                    buffer+=moved*UNIT;
                    if (buffer>=VOID_COST*UNIT) recipeCheckImmediately=true;
                }
            }
            if (moved>0) func_70296_d();
        }
    }
    @Override protected void runMachine(IGregTechTileEntity b, long tick) {
        if (!b.isAllowedToWork() || !mMachine || hasPort() && axis==null || kind==SIPHON && band==null) return;
        if (!PlantStructure.loaded(b, kind, groups)) {
            status = "等待结构区块加载";
            return;
        }
        if (kind==DISH) collected=0;
        if (hasPort() && tick%5==0) transfer();
        if (kind == SIPHON && tick % CYCLE == 0 && storedPsi > 0) {
            int amount = Math.min(storedPsi, groups * POINTS_PER_COMB / POINTS_PER_PARTICLE);
            sent = beam.send(YAZI, amount, 1000);
            sentAt = b.getWorld().func_82737_E();
            if (sent > 0) {
                storedPsi -= sent;
                recipeCheckImmediately = true;
                func_70296_d();
            }
        }
        super.runMachine(b, tick);
        if (kind == REACTOR) {
            if (branch != IDLE && tick % 4 == 0) sendProgress();
        } else if (activeTick>0 && b.getWorld().func_82737_E()-activeTick<10 && tick%10==0)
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
                if (buffer == BUFFER) return waitFor("缓存已满，检查虚能输出仓和管线", NO_RECIPE);
                if (!powered(COLLECT_EU)) return waitFor("供电不足", insufficientPower(COLLECT_EU));
                return start(CYCLE, -COLLECT_EU, "锁定裂隙");
            case REACTOR: return startReaction();
            case SIPHON:
                if (storedPsi >= psiCapacity()) return waitFor("缓存已满", NO_RECIPE);
                if (availableParticles() == 0) return waitFor("自由亚子不足", NO_RECIPE);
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
        if (kind == SIPHON) lEUt = -groups * COMB_EU;
        if (!powered(getActualEnergyUsage())) {
            status = "供电不足，暂停";
            return false;
        }
        if (kind == DISH) return collect(stack);
        if (kind == SIPHON) return siphon(stack);
        if (producing!=null) return emit(stack);
        if (mProgresstime + 1 >= mMaxProgresstime && (mOutputBusses.isEmpty() || !canOutputAll(mOutputItems))) {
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
            if (r.id.equals(lock)) {
                if (coordinates.isEmpty()) coordinates = r.x + ", " + r.y + ", " + r.z;
                return r;
            }
            if (d2 < nearest) {
                nearest = d2;
                best = r;
            }
        }
        lock = best == null ? "" : best.id;
        coordinates = best == null ? "" : best.x + ", " + best.y + ", " + best.z;
        return best;
    }
    private boolean collect(ItemStack stack) {
        RiftLedger.Rift r = target();
        if (r == null) {
            status = "寻找活动裂隙";
            return false;
        }
        if (buffer == BUFFER || r.remainingEscape() == 0) {
            status = buffer == BUFFER ? "缓存已满，检查虚能输出仓和管线" : "共享逸出额度已用尽";
            return false;
        }
        if (!super.onRunningTick(stack)) return false;
        RiftLedger ledger = RiftLedger.get(getBaseMetaTileEntity().getWorld());
        collected = (int)ledger.claimEscape(r.id, Math.min(COLLECT_RATE, BUFFER - buffer));
        buffer += collected;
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

    private int[] captureBand(IGregTechTileEntity b) {
        int[] a=PlantStructure.position(b,kind,-12,3,5);
        int[] end=PlantStructure.position(b,kind,12,3,5+8*(groups-1));
        int left=Math.min(a[0],end[0])>>4, right=Math.max(a[0],end[0])>>4;
        int top=Math.min(a[2],end[2])>>4, bottom=Math.max(a[2],end[2])>>4;
        int[] cells=new int[(right-left+9)*(bottom-top+9)*2];
        int cursor=0;
        for (int ring=0;ring<=4;ring++) for (int x=left-ring;x<=right+ring;x++) {
            for (int z=top-ring;z<=bottom+ring;z++) {
                if (ring>0 && x>left-ring && x<right+ring && z>top-ring && z<bottom+ring) continue;
                cells[cursor++]=x; cells[cursor++]=z;
            }
        }
        return cells;
    }
    private int nearby(int limit, boolean withdraw) {
        FreeYazi stock=FreeYazi.get(getBaseMetaTileEntity().getWorld());
        int remaining=limit;
        for (int i=0;i<band.length && remaining>0;i+=2) {
            int x=band[i], z=band[i+1];
            remaining-=(int)(withdraw ? stock.extract(x,z,remaining) : Math.min(remaining,stock.amount(x,z)));
        }
        return limit-remaining;
    }
    private int availableParticles() { return nearby(groups*POINTS_PER_COMB,false)/POINTS_PER_PARTICLE; }
    private boolean siphon(ItemStack stack) {
        int room = psiCapacity() - storedPsi;
        int available = Math.min(room, availableParticles());
        if (available <= 0) {
            status = room <= 0 ? "缓存已满" : "自由亚子不足";
            return false;
        }
        if (!super.onRunningTick(stack)) return false;
        status = "虹吸中";
        if (mProgresstime + 1 >= mMaxProgresstime) {
            // Both passes run on the server thread. Withdraw only whole particles.
            collected = nearby(available * POINTS_PER_PARTICLE, true) / POINTS_PER_PARTICLE;
            storedPsi += collected;
            capturedAt = getBaseMetaTileEntity().getWorld().func_82737_E();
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
                producing=choice.particle;
                beamCircuit=circuit; beamTicks=0; owed=RATE;
                func_70296_d();
                return resumeBeam();
            }
            return waitFor("等待靶材",NO_RECIPE);
        }
        int prior=beam.stock;
        beam.collect();
        if (prior!=beam.stock) func_70296_d();
        for (GTRecipe r:new GTRecipe[]{hes,aus}) {
            if (!r.mEnabled || !r.isRecipeInputEqual(false,false,1,fluids,items)) continue;
            if (mOutputBusses.isEmpty() || !canOutputAll(r.mOutputs)) return waitFor("等待输出总线",ITEM_OUTPUT_FULL);
            if (!powered(r.mEUt)) return waitFor("供电不足",insufficientPower(r.mEUt));
            int cost=r.mSpecialValue;
            // Only old inventory can supply this fluid. Keep paid Ψ if the target is removed.
            for (FluidStack f:fluids) {
                if (beam.stock>=cost) break;
                if (f==null || f.getFluid()!=Industry.BOUND_YAZI || f.amount<=0) continue;
                int amount=Math.min(f.amount,cost-beam.stock);
                f.amount-=amount; beam.stock+=amount;
                func_70296_d();
            }
            if (beam.stock<cost) { updateSlots(); return waitFor("束缚态亚子不足",NO_RECIPE); }
            if (!r.isRecipeInputEqual(true,false,1,fluids,items)) return NO_RECIPE;
            beam.stock-=cost;
            updateSlots();
            mOutputItems=new ItemStack[]{r.mOutputs[0].func_77946_l()};
            return start(r.mDuration,-r.mEUt,"粒子加速中");
        }
        return waitFor("等待靶材",NO_RECIPE);
    }
    private CheckRecipeResult resumeBeam() {
        mProgresstime=beamTicks;
        return start(CYCLE,-GENERATE_EU,"粒子加速中");
    }
    private boolean emit(ItemStack stack) {
        if (!beam.ready(producing)) { status="束流输出受阻"; return false; }
        if (!super.onRunningTick(stack)) return false;
        status="粒子加速中";
        if (++beamTicks<CYCLE) return true;
        lastRate=beam.send(producing,owed,ENERGIES[beamCircuit-1]);
        owed-=lastRate;
        if (owed>0) { beamTicks=CYCLE-1; return false; }
        producing=null; beamTicks=0;
        func_70296_d();
        return true;
    }

    @Override protected String shortStatus() {
        if (!mMachine) return "结构未成型";
        if (!getBaseMetaTileEntity().isAllowedToWork()) return "已停机";
        return status;
    }

    private String report() {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        if (b == null || !b.isServerSide()) return "";
        boolean running = mMachine && b.isAllowedToWork();
        String state = shortStatus();
        if (hasPort()) state += "\n虚能 " + buffer / UNIT + "/" + voidCapacity() / UNIT;
        if (kind == DISH) {
            if (!coordinates.isEmpty()) state += "\n目标 " + coordinates;
            state += "\n捕捉 " + (running ? collected : 0) + " 点/t · 余 " + buffer % UNIT
                + " 点\n送出 " + (running ? sent : 0) + " 虚能/5t";
        } else if (kind == REACTOR) {
            state += "\n反应 " + settledTicks + "/" + (branch == IDLE ? REACTION_TICKS : batchTicks) + " t";
            if (branch == GENERATE) state += "\n发电 " + (running && activeTick > 0 && b.getWorld().func_82737_E() - activeTick <= 1 && "发电中".equals(status) ? GENERATE_EU : 0) + " EU/t";
        } else if (kind == SIPHON) {
            long now = b.getWorld().func_82737_E();
            state += "\n" + groups + " 组 · " + storedPsi + "/" + psiCapacity() + " Ψ"
                + "\n采集 " + (running && now - capturedAt < CYCLE ? collected : 0)
                + " · 输出 " + (running && now - sentAt < CYCLE ? sent : 0) + " Ψ/s";
            if (mMachine && band != null) {
                FreeYazi field = FreeYazi.get(b.getWorld());
                long total = 0;
                for (int i = 0; i < band.length; i += 2)
                    total += Math.min(Long.MAX_VALUE - total, field.amount(band[i], band[i+1]));
                state += "\n自由亚子 " + total + " 点";
            }
        } else {
            state += "\n束缚态亚子 " + beam.stock + "/" + BeamTransport.CAPACITY + " Ψ";
            if (producing != null) state += "\n" + producing.getLocalisedName() + " · " + ENERGIES[beamCircuit-1]
                + " keV\n" + RATE + "/s · 聚焦 100%\n待发送 " + owed;
        }
        return state;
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
        lines.addAll(Arrays.asList(report().split("\n")));
        return lines.toArray(new String[0]);
    }
    @Override public void saveNBTData(NBTTagCompound n) {
        super.saveNBTData(n);
        if (kind==ACCELERATOR) {
            n.func_74768_a("boundStock",beam.stock);
            if (producing!=null) {
                n.func_74768_a("beamId",producing.getId());
                n.func_74768_a("beamCircuit",beamCircuit);
                n.func_74768_a("beamTicks",beamTicks);
                n.func_74768_a("owed",owed);
            }
        }
        if (kind == SIPHON) n.func_74768_a("siphonPsi", storedPsi);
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
            beam.stock=Math.max(0,Math.min(BeamTransport.CAPACITY,n.func_74762_e("boundStock")));
            int id=n.func_74762_e("beamId");
            beamCircuit=n.func_74762_e("beamCircuit");
            beamTicks=n.func_74762_e("beamTicks");
            owed=n.func_74762_e("owed");
            if (id>=0 && id<21 && beamCircuit>=1 && beamCircuit<=ENERGIES.length && beamTicks>=0 && beamTicks<CYCLE
                    && owed>0 && owed<=RATE) producing=Particle.getParticleFromId(id);
        }
        // Retain overflow after down-sizing. It can drain, but blocks further collection.
        if (kind == SIPHON) storedPsi = Math.max(0, n.func_74762_e("siphonPsi"));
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
