package com.erul.industry;

import static com.erul.industry.MegaJob.State.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;

import com.erul.industry.MegaJob.State;
import com.erul.industry.MegaLayout.Kind;
import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.enums.VoidingMode;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.StructureChecker;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gtnhlanth.common.hatch.MTEHatchInputBeamline;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

public final class MegaIndustry extends IndustryController<MegaIndustry>
        implements ISurvivalConstructable, FactoryUpgrades.Host {
    static final int GUI = 6;
    // The new lowest cap precedes all old steps. POWER + UNLIMITED must stay below SELECT.
    static final int UNLIMITED = 23;
    final FactoryUpgrades upgrades = new FactoryUpgrades();
    final List<MTEHatchInputBeamline> beams = new ArrayList<>();
    final List<net.minecraft.tileentity.TileEntity> essentiaOutputs = new ArrayList<>();
    final List<MTEHatch> auxiliaries = new ArrayList<>();
    private static final RecipeMap<?>[] NONE = new RecipeMap<?>[0];
    private final List<FactoryPort> linked = new ArrayList<>();
    private long nextHeartbeat;
    private String unavailable;
    boolean useSubstitute;
    int bioGlass;
    final java.util.Map<String,String> choices = new java.util.LinkedHashMap<>();
    String lockedRecipe = "", lockedProduct = "";
    String detail = "";
    final List<MegaJob> jobs = new ArrayList<>();
    final Kind kind;
    RecipeMap<?>[] maps;
    int selected, limit = Integer.MAX_VALUE, powerStep = UNLIMITED;
    State status = STRUCTURE, waiting = IDLE;
    BigInteger lastPower = BigInteger.ZERO;
    final List<MegaJob> recent = new ArrayList<>();
    private FaultList inspection;
    private MegaCycle cycle;
    private long nextManual;

    public static void register() {
        for (Kind kind : Kind.values()) {
            if (GregTechAPI.METATILEENTITIES[kind.id] != null) throw new IllegalStateException("Occupied MTE " + kind.id);
        }
        MegaCore.register();
        for (Kind kind : Kind.values()) new MegaIndustry(kind);
        MinecraftForge.EVENT_BUS.register(new UpgradeClick());
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new LateStages());
    }

    // Both client and dedicated server. A second END also covers schedulers at the same priority.
    public static final class LateStages {
        private int client, server;
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void client(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END && MegaStages.directory() != null && ++client == 2) finish();
        }
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void server(TickEvent.ServerTickEvent event) {
            if (event.phase == TickEvent.Phase.END && MegaStages.directory() != null && ++server == 2) finish();
        }
        private void finish() {
            MegaStages.lateRefresh();
            cpw.mods.fml.common.FMLCommonHandler.instance().bus().unregister(this);
        }
    }

    public static void recipes() { MegaCore.recipes(); }
    public static Object server(EntityPlayer p, Object machine) {
        return machine instanceof MegaIndustry ? new MegaMenu(p, (MegaIndustry) machine) : null;
    }
    @SideOnly(Side.CLIENT) public static Object client(Object menu) {
        return menu instanceof MegaMenu ? new MegaScreen((MegaMenu) menu) : null;
    }

    static String text(String key) { return StatCollector.func_74838_a("erul.mega." + key); }
    static String reason(State state) { return text("state." + state.name().toLowerCase(Locale.ROOT)); }
    String title() { return StatCollector.func_74838_a("gt.blockmachines.erulindustry." + kind.key + ".name"); }
    String feature() { return feature(kind); }
    private static String feature(Kind kind) {
        return text(kind.key + (kind == Kind.NIGHT || kind == Kind.STAR || kind == Kind.SKY ? ".process" : ".special"));
    }
    String stage(int index) { return index >= 0 && index < maps.length ? MegaStages.title(maps[index]) : text("choose"); }
    boolean substitute() { return kind == Kind.MAGIC && useSubstitute && ResearchHub.substitute(this); }
    boolean manualEnabled() { return unavailable == null && maps.length != 0; }

    private MegaIndustry(Kind kind) {
        super(kind.id, "erulindustry." + kind.key, kind.title);
        this.kind = kind;
        MegaStages.attach(this);
    }
    private MegaIndustry(String name, Kind kind) {
        super(name);
        this.kind = kind;
        MegaStages.attach(this);
    }

    @Override public MegaIndustry newMetaEntity(IGregTechTileEntity base) { return new MegaIndustry(mName, kind); }
    @Override public FactoryUpgrades upgrades() { return upgrades; }
    @Override public RecipeMap<?> getRecipeMap() { return maps == null || !manualEnabled() ? null : maps[selected]; }
    @Override public Collection<RecipeMap<?>> getAvailableRecipeMaps() {
        return maps == null ? java.util.Collections.emptyList() : Arrays.asList(MegaStages.maps(kind));
    }
    @Override public int getMaxParallelRecipes() { return upgrades == null ? 1 : Math.min(limit, upgrades.parallel()); }
    @Override public boolean getDefaultHasMaintenanceChecks() { return false; }
    @Override public boolean isCorrectMachinePart(ItemStack stack) { return true; }
    @Override public boolean supportsVoidProtection() { return true; }
    @Override public VoidingMode getVoidingMode() { return VoidingMode.VOID_NONE; }
    @Override protected IAlignmentLimits getInitialAlignmentLimits() {
        return (f, r, m) -> f.offsetY == 0 && f != ForgeDirection.UNKNOWN && r.ordinal() == 0 && m.ordinal() == 0;
    }
    @Override public IStructureDefinition<MegaIndustry> getStructureDefinition() { return MegaShape.get(kind); }
    @Override public void construct(ItemStack stack, boolean hints) {
        buildPiece(kind.key, stack, hints, kind.width / 2, kind.top(), 0);
    }
    @Override public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece(kind.key, stack, kind.width / 2, kind.top(), 0, budget, env, false, true);
    }
    @Override public void clearHatches() {
        super.clearHatches();
        if (beams != null) beams.clear();
        if (auxiliaries != null) auxiliaries.clear();
    }

    boolean inspect(FaultList list) {
        inspection = list;
        try { return checkStructure(true, getBaseMetaTileEntity()); }
        finally { inspection = null; }
    }

    private boolean shape(IGregTechTileEntity base) {
        if (inspection == null) return checkPiece(kind.key, kind.width / 2, kind.top(), 0);
        StructureChecker<MegaIndustry> checker = inspection.checker(this);
        getStructureDefinition().iterate(kind.key, base.getWorld(), getExtendedFacing(), base.getXCoord(),
            base.getYCoord(), base.getZCoord(), kind.width / 2, kind.top(), 0, checker);
        return checker.success;
    }

    private boolean loaded(IGregTechTileEntity base) {
        int[] a = new int[3], b = new int[3];
        getExtendedFacing().getWorldOffset(new int[]{-kind.width / 2, 0, 0}, a);
        getExtendedFacing().getWorldOffset(new int[]{kind.width / 2, 0, kind.depth - 1}, b);
        int x = base.getXCoord(), z = base.getZCoord();
        int right = (x + Math.max(a[0], b[0])) >> 4, back = (z + Math.max(a[2], b[2])) >> 4;
        for (int i = (x + Math.min(a[0], b[0])) >> 4; i <= right; i++) {
            for (int j = (z + Math.min(a[2], b[2])) >> 4; j <= back; j++) {
                if (!base.getWorld().func_72899_e(i << 4, base.getYCoord(), j << 4)) {
                    if (inspection != null) inspection.mark(3, i << 4, base.getYCoord(), j << 4);
                    return false;
                }
            }
        }
        return true;
    }

    String minimumTier() { return GTValues.VN[kind.tier] + "+"; }

    int hatchTier() {
        int max = -1;
        for (MTEHatch hatch : getExoticAndNormalEnergyHatchList()) {
            // Wireless receivers can report zero cable input. The installed tier gates the recipe voltage.
            if (hatch.isValid()) max = Math.max(max, Math.min(hatch.mTier, GTValues.V.length - 1));
        }
        return max;
    }

    long voltage() {
        int tier = hatchTier();
        return tier < kind.tier ? 0 : GTValues.V[tier];
    }

    static String recipeVoltage(int eut) {
        int tier = 0;
        while (tier + 1 < GTValues.V.length && GTValues.V[tier] < eut) tier++;
        return GTValues.VN[tier] + " · " + eut + " EU/t";
    }

    @Override public boolean checkMachine(IGregTechTileEntity base, ItemStack stack) {
        beams.clear();
        auxiliaries.clear();
        essentiaOutputs.clear();
        bioGlass = Integer.MAX_VALUE;
        if (!loaded(base)) status = UNLOADED;
        else if (!shape(base)) status = STRUCTURE;
        else if (hatchTier() < kind.tier) status = NEED_ENERGY;
        else if (mInputBusses.isEmpty() && mInputHatches.isEmpty() && mDualInputHatches.isEmpty()) status = NEED_INPUT;
        else if (mOutputBusses.isEmpty() && mOutputHatches.isEmpty() && essentiaOutputs.isEmpty() && !hasPort()) status = NEED_OUTPUT;
        else {
            status = IDLE;
            nextHeartbeat = 0;
            return true;
        }
        disconnect();
        return false;
    }

    private boolean hasPort() {
        for (IDualInputHatch h : mDualInputHatches) if (h instanceof FactoryPort) return true;
        return false;
    }

    static boolean live(IDualInputHatch hatch) {
        IGregTechTileEntity base = hatch.getBaseMetaTileEntity();
        return base != null && base.getMetaTileEntity() == hatch && base.getWorld() != null
            && base.getWorld().func_72899_e(base.getXCoord(), base.getYCoord(), base.getZCoord())
            && base.getWorld().func_147438_o(base.getXCoord(), base.getYCoord(), base.getZCoord()) == base;
    }

    private void disconnect() {
        for (FactoryPort port : linked) port.heartbeat(this, NONE);
        linked.clear();
        nextHeartbeat = 0;
    }

    private void heartbeat(long tick) {
        if (tick < nextHeartbeat) return;
        nextHeartbeat = tick + 20;
        for (java.util.Iterator<FactoryPort> it = linked.iterator(); it.hasNext();) {
            FactoryPort port = it.next();
            if (!mDualInputHatches.contains(port) || !live((IDualInputHatch) port)) {
                port.heartbeat(this, NONE);
                it.remove();
            }
        }
        for (IDualInputHatch h : mDualInputHatches) {
            if (!(h instanceof FactoryPort) || !live(h)) continue;
            FactoryPort port = (FactoryPort) h;
            if (!linked.contains(port)) linked.add(port);
            port.heartbeat(this, maps);
        }
    }

    @Override public void onUnload() { disconnect(); super.onUnload(); }
    @Override public void onRemoval() { disconnect(); super.onRemoval(); }
    @Override public void onFirstTick(IGregTechTileEntity base) {
        super.onFirstTick(base);
        if (base.isServerSide()) ResearchHub.sync(this);
    }

    // Handles prototypes, preloaded chunks and controllers deserialized before the late GT tables exist.
    void refreshStages(RecipeMap<?>[] next) {
        if (Arrays.equals(maps, next)) return;
        String wanted = unavailable != null ? unavailable : maps.length == 0 ? null : maps[selected].unlocalizedName;
        maps = next.clone();
        restoreStage(wanted);
        for (MegaJob job : jobs) job.stage = stageIndex(job.table);
        for (MegaJob job : recent) job.stage = stageIndex(job.table);
        RecipeMap<?> route = inputFilter();
        for (MTEHatchInputBus bus : mInputBusses) bus.mRecipeMap = route;
        for (MTEHatchInput hatch : mInputHatches) hatch.mRecipeMap = route;
        nextManual = nextHeartbeat = 0;
    }

    private RecipeMap<?> inputFilter() {
        RecipeMap<?> route = getRecipeMap();
        return BioProcesses.lab(route) || EssentiaWorks.handles(route) ? null : route;
    }

    private int stageIndex(String name) {
        for (int i = 0; i < maps.length; i++) if (maps[i].unlocalizedName.equals(name)) return i;
        return -1;
    }

    private void restoreStage(String name) {
        int index = stageIndex(name);
        selected = Math.max(0, index);
        unavailable = index < 0 ? name : null;
    }

    void select(int index) {
        unavailable = null;
        if (selected != index) {
            choices.clear();
            lockedRecipe = lockedProduct = "";
        }
        selected = index;
        RecipeMap<?> route = inputFilter();
        for (MTEHatchInputBus bus : mInputBusses) bus.mRecipeMap = route;
        for (MTEHatchInput hatch : mInputHatches) hatch.mRecipeMap = route;
        nextManual = 0;
    }

    BigInteger cap(int step) {
        return step == UNLIMITED ? BigInteger.ONE.shiftLeft(128) : BigInteger.valueOf(GTValues.V[kind.tier]).shiftLeft(step * 2);
    }

    @Override public void onPostTick(IGregTechTileEntity base, long tick) {
        if (base.isServerSide() && status == UNLOADED && tick % 40 == 0 && loaded(base)) checkStructure(true, base);
        super.onPostTick(base, tick);
        if (base.isServerSide()) {
            if (mMachine) heartbeat(tick);
            else if (!linked.isEmpty()) disconnect();
        }
    }

    @Override public void stopMachine(ShutDownReason reason) {
        if (reason == ShutDownReasonRegistry.STRUCTURE_INCOMPLETE) {
            clearDisplay();
            return;
        }
        super.stopMachine(reason);
        lastPower = BigInteger.ZERO;
    }

    private void clearDisplay() {
        mProgresstime = mMaxProgresstime = 0;
        lastPower = BigInteger.ZERO;
        lEUt = 0;
    }

    @Override protected void runMachine(IGregTechTileEntity base, long tick) {
        clearDisplay();
        if (!loaded(base)) {
            status = UNLOADED;
            mMachine = false;
            disconnect();
            return;
        }
        heartbeat(tick);
        if (!base.isAllowedToWork()) return;
        ResearchHub.sync(this);
        long available = voltage();
        if (available == 0) { status = NEED_ENERGY; return; }
        if (base.getOwnerUuid() == null) { status = OWNER; return; }
        cycle = new MegaCycle(this, base.getOwnerUuid(), available);
        try {
            cycle.resume();
            if (cycle.space()) cycle.orders();
            if (cycle.space() && tick >= nextManual && cycle.hasManualInputs()) {
                int start = jobs.size();
                boolean committed = false;
                try { committed = checkRecipe(); }
                finally { if (!committed) cycle.rollback(start); }
                // Only now may GT discard empty local stacks. Stocking hatches have completed their debit.
                if (committed) { cycle.commitManual(); updateSlots(); }
                nextManual = tick + (committed ? 1 : 10);
            }
            if (cycle.finish()) nextManual = 0;
        } finally { cycle = null; }
    }

    // Use GT's transaction boundary for ordinary stocking hatches and older dual-input assemblies.
    @Override public CheckRecipeResult checkProcessing() {
        return cycle != null && cycle.manual() ? SUCCESSFUL : NO_RECIPE;
    }

    @Override protected String shortStatus() {
        if (status == NEED_ENERGY) return minimumTier() + " " + reason(status);
        return reason(mMachine && !getBaseMetaTileEntity().isAllowedToWork() ? OFF : status);
    }
    // GT caches a builder per MTE id, sometimes before the final recipe publication.
    private static final class StageTooltip extends MultiblockTooltipBuilder {
        private final Kind kind;
        private Object directory;
        private String[] updated;
        StageTooltip(Kind kind) {
            this.kind = kind;
            this.directory = MegaStages.directory();
        }
        @Override public String[] getInformation() {
            Object current = MegaStages.directory();
            if (current != directory) {
                updated = tooltip(kind).getInformation();
                directory = current;
            }
            return updated == null ? super.getInformation() : updated;
        }
    }

    @Override protected MultiblockTooltipBuilder createTooltip() { return tooltip(kind); }

    private static MultiblockTooltipBuilder tooltip(Kind kind) {
        List<String> types = MegaStages.typeLines(kind);
        MultiblockTooltipBuilder tip = new StageTooltip(kind).addMachineType(types.get(0));
        for (int i = 1; i < types.size(); i++) tip.addInfo("    " + types.get(i));
        if (kind == Kind.MAGIC) tip.addInfo("点击主控的「普通仓」工段名查看全部工艺");
        tip.addInfo(text(kind.key + (kind == Kind.STAR || kind == Kind.NIGHT ? ".intro" : ".tip")))
            .addInfo(text("operation")).beginStructureBlock(kind.width, kind.height, kind.depth, true)
            .addController(text("controller")).addStructureInfo(text("wiring"))
            .addStructureInfo(feature(kind)).addStructureInfo(text("research"));
        if (kind == Kind.MATTER) tip.addStructureInfo("六处无尽或永恒线圈按最低温度运行。")
            .addStructureInfo("培养槽：每罐朝前玻璃窗左三格、高 10 格的位置为硼玻璃检定点；辐射仓装于通用仓位。")
            .addStructureInfo("生物实验模块和菌种培养皿放主控槽。DNA 保留样本放普通输入总线。");
        return tip.addEnergyHatch(GTValues.VN[kind.tier] + "+ " + text("voltage"), 1)
            .addStructureHint(MegaShape.ports(kind), 1).toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity base, ForgeDirection side, ForgeDirection front,
            int color, boolean active, boolean redstone) {
        if (side != front) return new ITexture[]{PulseTile.casing};
        if (kind == Kind.NIGHT) return new ITexture[]{PulseTile.casing, TextureFactory.of(active
            ? BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER_ACTIVE : BlockIcons.OVERLAY_FRONT_VACUUM_FREEZER)};
        if (kind == Kind.STAR) return new ITexture[]{PulseTile.casing, TextureFactory.of(active
            ? BlockIcons.OVERLAY_FRONT_SCANNER_ACTIVE : BlockIcons.OVERLAY_FRONT_SCANNER),
            TextureFactory.builder().addIcon(active ? BlockIcons.OVERLAY_FRONT_SCANNER_ACTIVE_GLOW
                : BlockIcons.OVERLAY_FRONT_SCANNER_GLOW).glow().build()};
        if (kind == Kind.WORKS) return new ITexture[]{PulseTile.casing, TextureFactory.of(active
            ? BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE : BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE)};
        if (kind == Kind.MATTER) return new ITexture[]{PulseTile.casing, TextureFactory.of(active
            ? BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE : BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER)};
        if (kind == Kind.MAGIC) return new ITexture[]{PulseTile.casing, TextureFactory.of(active
            ? BlockIcons.OVERLAY_FRONT_MULTI_BREWERY_ACTIVE : BlockIcons.OVERLAY_FRONT_MULTI_BREWERY)};
        if (!active) return new ITexture[]{PulseTile.casing, TextureFactory.of(BlockIcons.OVERLAY_FUSION3)};
        return new ITexture[]{PulseTile.casing, TextureFactory.of(BlockIcons.OVERLAY_FUSION3),
            TextureFactory.builder().addIcon(BlockIcons.OVERLAY_FUSION3_GLOW).glow().build()};
    }

    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (player.func_70093_af() && player.func_71045_bC() == null) return upgrades.open(base, player);
        if (base.isServerSide() && base.func_70300_a(player)) FMLNetworkHandler.openGui(player, Industry.instance,
            GUI, base.getWorld(), base.getXCoord(), base.getYCoord(), base.getZCoord());
        return true;
    }

    // BaseMetaTileEntity routes empty-hand sneaking to covers before it reaches the MTE.
    public static final class UpgradeClick {
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void click(PlayerInteractEvent event) {
            EntityPlayer player = event.entityPlayer;
            if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || event.useBlock == Event.Result.DENY
                    || !player.func_70093_af() || player.func_71045_bC() != null || event.world.field_72995_K) return;
            Object tile = event.world.func_147438_o(event.x, event.y, event.z);
            if (!(tile instanceof IGregTechTileEntity)) return;
            IGregTechTileEntity base = (IGregTechTileEntity) tile;
            if (!(base.getMetaTileEntity() instanceof MegaIndustry) || base.hasCoverAtSide(ForgeDirection.getOrientation(event.face))
                    || !base.func_70300_a(player)) return;
            MegaIndustry machine = (MegaIndustry) base.getMetaTileEntity();
            if (machine.upgrades.open(base, player)) event.setCanceled(true);
        }
    }

    // GT may query drops before removal. Snapshot only, leaving the live controller authoritative until invalidation.
    private void saveController(NBTTagCompound tag) {
        upgrades.save(tag);
        tag.func_74768_a("megaStage", selected);
        tag.func_74778_a("worksRecipe", lockedRecipe);
        tag.func_74778_a("worksProduct", lockedProduct);
        if (unavailable != null) tag.func_74778_a("megaTable", unavailable);
        else if (maps.length != 0) tag.func_74778_a("megaTable", maps[selected].unlocalizedName);
        if (kind == Kind.MAGIC) tag.func_74757_a("megaSubstitute", useSubstitute);
        tag.func_74768_a("megaLimit", limit);
        tag.func_74768_a("megaPowerStep", powerStep);
        tag.func_74768_a("megaPowerBase", kind.tier);
        NBTTagList list = new NBTTagList();
        for (MegaJob job : jobs) list.func_74742_a(job.save());
        tag.func_74782_a("megaJobs", list);
    }
    @Override public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        saveController(tag);
    }
    @Override public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        saveController(tag);
    }
    @Override public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        upgrades.load(tag);
        lockedRecipe = tag.func_74779_i("worksRecipe");
        lockedProduct = tag.func_74779_i("worksProduct");
        int old = tag.func_74762_e("megaStage");
        // Resolve legacy indices before filtering. Retired Star 2/3 wait for an explicit new selection.
        restoreStage(tag.func_74764_b("megaTable") ? tag.func_74779_i("megaTable")
            : tag.func_74764_b("megaStage") ? MegaStages.legacy(kind, old) : null);
        useSubstitute = kind == Kind.MAGIC && tag.func_74767_n("megaSubstitute");
        limit = tag.func_74762_e("megaLimit");
        if (limit <= 0) limit = Integer.MAX_VALUE;
        // Old controllers started one GT tier higher. Keep their exact cap, including the old unlimited step.
        int baseTier = tag.func_74764_b("megaPowerBase") ? tag.func_74762_e("megaPowerBase") : kind.tier + 1;
        int step = tag.func_74764_b("megaPowerStep") ? tag.func_74762_e("megaPowerStep") : UNLIMITED;
        powerStep = step >= UNLIMITED ? UNLIMITED : (int) Math.max(0, Math.min(UNLIMITED, (long) step + baseTier - kind.tier));
        jobs.clear();
        recent.clear();
        NBTTagList list = tag.func_150295_c("megaJobs", 10);
        for (int i = 0; i < list.func_74745_c(); i++) {
            MegaJob job = MegaJob.load(list.func_150305_b(i), this);
            if (job != null) jobs.add(job);
        }
        clearDisplay();
    }
}
