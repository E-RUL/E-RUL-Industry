package com.erul.industry;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.util.Vec3Impl;
import gregtech.api.util.MultiblockTooltipBuilder;
import java.util.List;
import java.util.ArrayList;
import gregtech.api.metatileentity.implementations.MTEHatch;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.render.TextureFactory;
import gregtech.api.util.GTOreDictUnificator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.TierEU.RECIPE_UV;
import static com.erul.industry.ResearchLayout.*;

/** A terminal is replaceable. All authority belongs to the overworld team record. */
public final class ResearchHub extends IndustryController<ResearchHub> implements ISurvivalConstructable {
    static final int GUI = 9;
    private static final int ID = 31921;
    private static final String NAME = "erulindustry.research_hub";
    private static ItemStack item;

    static void register() {
        if (GregTechAPI.METATILEENTITIES[ID] != null) throw new IllegalStateException("Occupied MTE " + ID);
        item = new ResearchHub(ID).getStackForm(1);
        if (cpw.mods.fml.common.FMLCommonHandler.instance().getSide().isClient()) ResearchScreen.register();
    }
    public static ItemStack stack() { return item.func_77946_l(); }

    static void recipes() {
        if (EdenRecipes.recipe(Hull_UV.get(1), Sensor_UV.get(4), Emitter_UV.get(4),
                new ItemStack(goodgenerator.loader.Loaders.circuitWrap, 4, 8), Field_Generator_ZPM.get(2),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Europium, 16))
            .fluidInputs(Materials.SolderingAlloy.getMolten(4608)).itemOutputs(stack())
            .duration(1200).eut(RECIPE_UV).addTo(RecipeMaps.assemblerRecipes).isEmpty())
            throw new IllegalStateException("Rejected research centre recipe");
    }

    private ResearchHub(int id) { super(id, NAME, "联合研发中心"); }
    private ResearchHub() { super(NAME); }
    @Override public ResearchHub newMetaEntity(IGregTechTileEntity base) { return new ResearchHub(); }
    @Override public boolean getDefaultHasMaintenanceChecks() { return false; }
    @Override public boolean isCorrectMachinePart(ItemStack stack) { return true; }
    @Override public IStructureDefinition<ResearchHub> getStructureDefinition() { return ResearchShape.SHAPE; }
    @Override public void construct(ItemStack s, boolean hints) { buildPiece("hub", s, hints, LEFT, TOP, FRONT); }
    @Override public int survivalConstruct(ItemStack s,int budget,ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece("hub", s, LEFT, TOP, FRONT, budget, env, false, false);
    }
    @Override protected com.gtnewhorizon.structurelib.alignment.IAlignmentLimits getInitialAlignmentLimits() {
        return (face,r,flip) -> face.offsetY == 0 && face != ForgeDirection.UNKNOWN && r.ordinal()==0 && flip.ordinal()==0;
    }
    final List<MTEHatchDataInput> inputs = new ArrayList<>();
    private FaultList inspection;
    int state, received;
    static final String[] STATUS = {"结构缺件","缺少 UV 能源仓","缺少算力输入仓","等待研究","等待算力",
        "能源不足","研究中","已暂停","团队未连接","其他中心正在研发","等待工艺条件","等待建筑区块加载"};

    @Override public void clearHatches() {
        super.clearHatches();
        inputs.clear();
    }
    boolean inspect(FaultList list) {
        inspection = list;
        try { return checkStructure(true,getBaseMetaTileEntity()); }
        finally { inspection = null; }
    }
    // One real occupied column per chunk. Neither the console nor the running tick may
    // force-load a neighbouring machine room or use an old hatch list after unloading.
    private final List<int[]> columns = new ArrayList<>(6);
    private void indexColumns(IGregTechTileEntity b) {
        columns.clear();
        int[] local = new int[3], world = new int[3];
        for (int z = 0; z < DEPTH; z++) {
            String pavement = ResearchShape.FLOOR[z];
            next: for (int x = 0; x < WIDTH; x++) {
                if (pavement.charAt(x) == ' ') continue;
                local[0] = x - LEFT;
                local[2] = z - FRONT;
                getExtendedFacing().getWorldOffset(local, world);
                int wx = b.getXCoord() + world[0], wz = b.getZCoord() + world[2];
                for (int[] c : columns)
                    if ((c[0] >> 4) == (wx >> 4) && (c[1] >> 4) == (wz >> 4)) continue next;
                columns.add(new int[]{wx, wz});
            }
        }
    }

    private boolean loaded(IGregTechTileEntity b) {
        for (int[] c : columns) if (!b.getWorld().func_72899_e(c[0], b.getYCoord(), c[1])) {
            if (inspection != null) inspection.mark(3, c[0], b.getYCoord(), c[1]);
            state = 11;
            return false;
        }
        return true;
    }

    @Override public boolean checkMachine(IGregTechTileEntity b,ItemStack s) {
        indexColumns(b);
        if (b.isServerSide() && !loaded(b)) return false;
        boolean valid;
        if (inspection != null) {
            gregtech.api.structure.StructureChecker<ResearchHub> checker = inspection.checker(this);
            getStructureDefinition().iterate("hub",b.getWorld(),getExtendedFacing(),b.getXCoord(),b.getYCoord(),
                b.getZCoord(), LEFT, TOP, FRONT, checker);
            valid = checker.success;
        } else valid = checkPiece("hub", LEFT, TOP, FRONT);
        if (!valid) state = 0;
        else if (inputs.isEmpty()) state = 2;
        else if (getExoticAndNormalEnergyHatchList().stream().noneMatch(h -> h.mTier>=8)) state = 1;
        else {
            if (state < 3 || state == 11) state = 3;
            return true;
        }
        return false;
    }
    @Override protected MultiblockTooltipBuilder createTooltip() {
        return new MultiblockTooltipBuilder().addMachineType("联合研发中心")
            .addInfo("将算力与研究物资转化为全队共享的工艺和性能。")
            .beginStructureBlock(WIDTH, HEIGHT, DEPTH, true)
            .addController("中庭台座前缘正中，离底一格，正面朝入口")
            .addStructureInfo("前方留六格，后方留八格，两侧各留十一格。")
            .addStructureInfo("后部接口与两翼外侧的 UV 外壳可换仓。")
            .addOtherStructurePart("算力输入仓", "至少一个，支持有线或无线", 1)
            .addEnergyHatch("UV 及以上", 1)
            .addStructureInfo("改建保留团队课题与进度。")
            .toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity base,ForgeDirection side,ForgeDirection front,
            int color,boolean active,boolean redstone) {
        ITexture casing = gregtech.api.casing.Casings.UVMachineCasing.getCasingTexture();
        if (side!=front) return new ITexture[]{casing};
        return new ITexture[]{casing,TextureFactory.of(active ? BlockIcons.OVERLAY_FRONT_SCANNER_ACTIVE
            : BlockIcons.OVERLAY_FRONT_SCANNER), TextureFactory.builder().addIcon(active ?
            BlockIcons.OVERLAY_FRONT_SCANNER_ACTIVE_GLOW : BlockIcons.OVERLAY_FRONT_SCANNER_GLOW).glow().build()};
    }

    int status() {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        return mMachine && b != null && !b.isAllowedToWork() ? 7 : state;
    }
    @Override protected String shortStatus() {
        ResearchData.Team t = team(getBaseMetaTileEntity());
        if (t == null || t.active < 0 || status()!=6) return STATUS[status()];
        ResearchNode n = ResearchNode.of(t.active);
        return n.name + "  " + (100L*t.progress/n.work) + "%  " + received + " CWU/t";
    }

    private int offered(IGregTechTileEntity base) {
        Vec3Impl position = new Vec3Impl(base.getXCoord(),base.getYCoord(),base.getZCoord());
        int total = 0;
        for (MTEHatchDataInput hatch : inputs) {
            if (!hatch.isValid() || hatch.q == null) continue;
            Long value = hatch.q.contentIfNotInTrace(position);
            if (value != null && value > 0) total += (int)Math.min(Integer.MAX_VALUE-total,value);
        }
        return total;
    }
    private boolean supplyPower() {
        // GT drains a partial balance on failure. Preflight the same eligible hatches before withdrawing.
        List<MTEHatch> powered = new ArrayList<>();
        for (MTEHatch hatch : getExoticAndNormalEnergyHatchList()) {
            if (hatch.mTier >= 8 && hatch.isValid() && VoidEndpoint.installed(hatch.getBaseMetaTileEntity())) powered.add(hatch);
        }
        return drainUV(powered);
    }
    static boolean drainUV(List<MTEHatch> powered) {
        long need = RECIPE_UV;
        for (MTEHatch hatch : powered) {
            need -= Math.min(need, Math.max(0L, hatch.getBaseMetaTileEntity().getStoredEU()));
            if (need == 0) return gregtech.api.util.ExoticEnergyInputHelper.drainEnergy(RECIPE_UV, powered);
        }
        return false;
    }

    @Override protected void runMachine(IGregTechTileEntity b,long tick) {
        mMaxProgresstime = mProgresstime = received = 0;
        lEUt = 0;
        if (!mMachine || !b.isAllowedToWork() || !loaded(b)) return;
        if ((state == 11 || columns.isEmpty()) && !checkStructure(true, b)) return;
        ResearchData.Team team = team(b);
        if (team == null) { state = 8; return; }
        if (team.active < 0) { state = 3; return; }
        ResearchNode n = ResearchNode.of(team.active);
        if (!n.visible()) { state = 10; return; }
        int offered = offered(b);
        if (offered == 0) { state = 4; return; }
        int used = team.run(net.minecraftforge.common.DimensionManager.getWorld(0).func_82737_E(),
            offered, this::supplyPower);
        if (used<=0) { state = used < 0 ? 5 : 9; return; }
        state = 6;
        lEUt = -RECIPE_UV;
        received = used;
        mEfficiency = mEfficiencyIncrease = 10000;
        mMaxProgresstime = n.work;
        mProgresstime = team.active < 0 ? n.work : team.progress;
        b.func_70296_d();
    }

    static boolean authorized(IGregTechTileEntity b, EntityPlayer player) {
        return b != null && b.isServerSide() && player != null && player.field_70170_p == b.getWorld()
            && player.func_70092_e(b.getXCoord() + .5, b.getYCoord() + .5, b.getZCoord() + .5) <= 64
            && VoidEndpoint.installed(b) && b.func_70300_a(player)
            && VoidEndpoint.authorized(b.getOwnerUuid(), player.func_110124_au());
    }
    @Override public boolean onRightclick(IGregTechTileEntity b, EntityPlayer p) {
        if (authorized(b, p)) {
            FMLNetworkHandler.openGui(p, Industry.instance, GUI, b.getWorld(), b.getXCoord(), b.getYCoord(), b.getZCoord());
        } else if (b.isServerSide()) {
            p.func_145747_a(new net.minecraft.util.ChatComponentTranslation(NAME + ".denied"));
        }
        return true;
    }

    static ResearchData.Team team(IGregTechTileEntity base) {
        return base == null || !base.isServerSide() ? null : ResearchData.forOwner(base.getOwnerUuid());
    }

    private static ResearchData.Team refresh(MegaIndustry m) {
        IGregTechTileEntity b = m.getBaseMetaTileEntity();
        if (b == null || !b.isServerSide()) return null;
        ResearchData.Team team = team(b);
        if (team == null) {
            m.upgrades.resetView();
            return null;
        }
        FactoryUpgrades shared = team.factories[m.kind.ordinal()];
        if (m.upgrades.importInto(shared)) {
            team.dirty();
            b.func_70296_d();
        }
        m.upgrades.unpack(shared.packed());
        return team;
    }

    static void sync(MegaIndustry m) { refresh(m); }

    static boolean unlocked(MegaIndustry m, RecipeMap<?> map) {
        if (map == null || m == null || m.maps == null) return false;
        for (RecipeMap<?> stage : m.maps) if (stage == map) {
            ResearchData.Team t = refresh(m);
            if (t == null) return false;
            return t.has(map);
        }
        return false;
    }


    static int slots(IGregTechTileEntity base) {
        ResearchData.Team t = team(base);
        return t == null ? 1024 : t.slots();
    }

    static boolean importSlots(IGregTechTileEntity base, int oldCapacity) {
        if (base == null || !(base.getMetaTileEntity() instanceof Jingwei)) return false;
        ResearchData.Team t = team(base);
        if (t == null) return false;
        t.mergeSlots(oldCapacity);
        return true;
    }

}
