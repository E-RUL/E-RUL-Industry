package com.erul.industry;

import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;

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
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchDynamo;
import gregtech.api.util.GTUtility;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.MultiblockTooltipBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import gregtech.api.objects.ItemData;
import static com.erul.industry.MagnetFuel.*;

public final class MagnetGenerator extends IndustryController<MagnetGenerator> implements ISurvivalConstructable {
    static final int ID = 31908;
    static ItemStack controller;
    int core, coil;
    private MTEHatchDynamo output;
    private String status = "待机";
    private long credit, power, delivered;
    private int litres, mode, grade, warmup;
    private long activeAt = -100;

    static void register() {
        if (GregTechAPI.METATILEENTITIES[ID] != null) throw new IllegalStateException("Occupied MTE " + ID);
        controller = new MagnetGenerator().getStackForm(1);
    }
    private MagnetGenerator() { super(ID, "erulindustry.magnet", "Wildfire Magnetohydrodynamic Generator"); }
    private MagnetGenerator(String name) { super(name); }
    @Override public MagnetGenerator newMetaEntity(IGregTechTileEntity b) { return new MagnetGenerator(mName); }
    @Override public RecipeMap<?> getRecipeMap() { return MAP; }
    @Override protected MultiblockTooltipBuilder createTooltip() {
        return new MultiblockTooltipBuilder().addInfo("约束野火等离子束发电，可在束流中同化辅料。")
            .beginStructureBlock(25, 25, 64, true).addController("激发室前端正中，水平朝外")
            .addStructureInfo("正上方一格安装约束核心，沿后方布置六组同级线圈。")
            .addStructureInfo("投影器 1～6 个选核心，线圈每两档升级一次。")
            .addStructureInfo("提示点 1 可换流体输入仓、输入总线和一只动力仓。")
            .addStructureInfo("仓口朝外，动力仓可用多安、激光或已绑定的无线仓。")
            .addStructureInfo("主控留空直接发电，电路 20 同化流体，21 同化总线材料。")
            .addStructureHint("流体输入仓、输入总线或动力仓", 1).toolTipFinisher();
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection front,
            int color, boolean active, boolean redstone) {
        return new ITexture[]{side == front ? SubspaceBlocks.Front.MAGNET.texture(active) : MagnetBlocks.casing};
    }
    @Override protected IAlignmentLimits getInitialAlignmentLimits() {
        return (f, r, m) -> f.offsetY == 0 && f != ForgeDirection.UNKNOWN && r.ordinal() == 0 && m.ordinal() == 0;
    }
    @Override public boolean getDefaultHasMaintenanceChecks() { return false; }
    @Override public boolean isCorrectMachinePart(ItemStack s) { return true; }
    @Override public IStructureDefinition<MagnetGenerator> getStructureDefinition() { return MagnetShape.STRUCTURE; }
    @Override public void construct(ItemStack s, boolean hints) { buildPiece("main", s, hints, 12, 12, 0); }
    @Override public int survivalConstruct(ItemStack s, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece("main", s, 12, 12, 0, budget, env, false, false);
    }
    // The last coil stage consumes denser plasma. Preserve the preceding stage's throughput on lighter feeds.
    private int flow(int fuelGrade) {
        return tier() == 5 && fuelGrade < 2 ? FLOW[4] : FLOW[tier()];
    }
    private boolean loaded(IGregTechTileEntity b) {
        ForgeDirection f = b.getFrontFacing();
        int dx = 63 * f.offsetX, dz = 63 * f.offsetZ;
        int x = b.getXCoord(), z = b.getZCoord();
        int w = 12 * Math.abs(f.offsetZ), d = 12 * Math.abs(f.offsetX);
        for (int i = (x - w - Math.max(0, dx)) >> 4; i <= (x + w - Math.min(0, dx)) >> 4; i++)
            for (int k = (z - d - Math.max(0, dz)) >> 4; k <= (z + d - Math.min(0, dz)) >> 4; k++)
                if (!b.getWorld().func_72899_e(i << 4, b.getYCoord(), k << 4)) return false;
        return true;
    }
    @Override public boolean checkMachine(IGregTechTileEntity b, ItemStack s) {
        List<StructureError> errors = new ArrayList<>();
        checkMachine(b, s, errors);
        return errors.isEmpty();
    }
    @Override public void checkMachine(IGregTechTileEntity b, ItemStack s, List<StructureError> errors) {
        output = null;
        coil = core = 0;
        if (!loaded(b)) { errors.add(StructureErrors.of("erulindustry.structure.unloaded")); return; }
        if (!checkPiece("main", 12, 12, 0, errors)) return;
        checkHatchMin(errors, InputHatch, 1);
        java.util.Set<MTEHatch> dynamos = new java.util.HashSet<>(mDynamoHatches);
        dynamos.addAll(mExoticDynamoHatches);
        if (dynamos.size() != 1 || !(dynamos.iterator().next() instanceof MTEHatchDynamo)) {
            errors.add(StructureErrors.of("erulindustry.structure.magnet_output"));
            return;
        }
        output = (MTEHatchDynamo)dynamos.iterator().next();
        // The generator accepts ordinary ore-dictionary metals beyond the examples shown in NEI.
        for (gregtech.api.metatileentity.implementations.MTEHatchInputBus bus : mInputBusses) bus.mRecipeMap = null;
    }
    int tier() { return Math.min(core, coil * 2); }
    private long room() {
        if (output == null || !output.isValid()) return 0;
        IGregTechTileEntity tile = output.getBaseMetaTileEntity();
        if (tile.getMetaTileEntity() != output || output.maxAmperesOut() <= 0 || output.maxEUOutput() <= 0) return 0;
        if (output instanceof tectech.thing.metaTileEntity.hatch.MTEHatchWirelessDynamoMulti && tile.getOwnerUuid() == null) return 0;
        long amps = output.maxAmperesOut();
        long limit = Math.min(Long.MAX_VALUE / amps, output.maxEUOutput()) * amps;
        return Math.min(limit, Math.max(0L, tile.getEUCapacity() - tile.getStoredEU()));
    }
    private int circuit() {
        ItemStack slot = getControllerSlot();
        if (slot == null || slot.func_77973_b() != GTUtility.getIntegratedCircuit(20).func_77973_b()) return 0;
        return slot.func_77960_j();
    }
    private long assimilate(List<FluidStack> fluids, long budget) {
        int selection = circuit();
        if (selection == 20) for (FluidStack f : fluids) {
            int price = bonus(f.getFluid(), grade, tier());
            if (price <= 0) continue;
            int amount = (int)Math.min(Math.min(litres * 100, f.amount), budget / price);
            if (amount <= 0) continue;
            int paid = depleteInputQuantity(new FluidStack(f, amount), false);
            if (paid > 0) { mode = 20; return (long)paid * price; }
        }
        if (selection == 21 && tier() == 6 && grade == 2) {
            for (gregtech.api.metatileentity.implementations.MTEHatchInputBus bus : mInputBusses) {
                if (!bus.isValid()) continue;
                for (int slot = 0; slot < bus.func_70302_i_(); slot++) {
                    if (!bus.isValidSlot(slot) || slot == bus.getCircuitSlot()) continue;
                    ItemStack input = bus.func_70301_a(slot);
                    ItemData item = commodity(input);
                    if (item == null) continue;
                    int units = ninths(item);
                    long value = (long)units * price(item.mMaterial.mMaterial);
                    int count = (int)Math.min(Math.min(input.field_77994_a, litres * 9 / units), budget / value);
                    if (count <= 0) continue;
                    ItemStack taken = bus.func_70298_a(slot, count);
                    if (taken == null || taken.field_77994_a <= 0) continue;
                    bus.func_70296_d();
                    mode = 21;
                    return value * taken.field_77994_a;
                }
            }
        }
        return 0;
    }
    @Override protected boolean shouldCheckRecipeThisTick(long tick) {
        return tick % 10 == 0 || super.shouldCheckRecipeThisTick(tick);
    }
    @Override public CheckRecipeResult checkProcessing() {
        if (mMaxProgresstime > 0 || tier() <= 0 || !getBaseMetaTileEntity().isAllowedToWork()) return NO_RECIPE;
        long budget = Math.min(2_500_000_000L, room()) * 20;
        if (budget == 0) { status = "动力仓已满或未绑定"; return NO_RECIPE; }
        if (credit == 0) {
            List<FluidStack> fluids = getStoredFluids();
            status = "等待野火等离子体";
            mode = 0;
            for (FluidStack f : fluids) {
                int g = grade(f);
                if (g < 0 || f.amount <= 0) continue;
                if (g * 2 >= tier()) { status = "需要更高等级的核心或线圈"; continue; }
                int requested = (int)Math.min(flow(g), budget / HEAT[g]);
                if (requested == 0) { status = "动力仓可用功率不足"; continue; }
                litres = depleteInputQuantity(plasma(g, requested), false);
                if (litres <= 0) continue;
                grade = g;
                credit = (long)litres * HEAT[g];
                credit += assimilate(fluids, budget - credit);
                power = (credit + 19) / 20;
                updateSlots();
                func_70296_d();
                break;
            }
            if (credit == 0) return NO_RECIPE;
        }
        mEfficiency = mEfficiencyIncrease = 10000;
        mMaxProgresstime = 20;
        lEUt = 0;
        status = "正在激发";
        return GENERATING;
    }
    @Override protected void runMachine(IGregTechTileEntity b, long tick) {
        delivered = 0;
        if (!mMachine || !b.isAllowedToWork() || !loaded(b) || tier() == 0) return;
        super.runMachine(b, tick);
        if (delivered > 0) {
            warmup = tick - activeAt > 12 ? 1 : Math.min(80, warmup + 1);
            activeAt = tick;
            if (tick % 4 == 0) {
                int load = (int)Math.min(100, delivered * 2000 / ((long)FLOW[tier()] * HEAT[(tier() - 1) / 2]));
                PlantSignal.magnet(b, load, mode, warmup);
            }
        }
    }
    @Override public boolean onRunningTick(ItemStack stack) {
        if (credit <= 0) return true;
        if (!getBaseMetaTileEntity().isAllowedToWork()) return false;
        long send = Math.min(Math.min(power, credit), room());
        if (send == 0 || !output.getBaseMetaTileEntity().increaseStoredEnergyUnits(send, false)) {
            status = "等待动力仓腾出空间";
            delivered = 0;
            return false;
        }
        credit -= send;
        delivered = send;
        status = mode == 0 ? "等离子束发电中" : "同化发电中";
        func_70296_d();
        return credit == 0 || mProgresstime < mMaxProgresstime - 1;
    }
    @Override protected String shortStatus() { return !mMachine ? "结构未成型" : getBaseMetaTileEntity().isAllowedToWork() ? status : "已停机"; }
    private String report() {
        return "核心 " + core + " · 线圈 " + coil + " · 上限 " + flow(grade) + " L/s\n"
            + litres + " L/批 · " + delivered + " EU/t\n待输出 " + credit + " EU";
    }
    @Override protected MTEMultiBlockBaseGui<?> getGui() {
        return new MTEMultiBlockBaseGui<MagnetGenerator>(this) {
            @Override protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel panel) {
                ListWidget<IWidget, ?> terminal = super.createTerminalTextWidget(sync, panel);
                StringSyncValue readings = new StringSyncValue(multiblock::report);
                sync.syncValue("erulMagnet", readings);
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
        n.func_74772_a("magnetCredit", credit);
        n.func_74772_a("magnetPower", power);
        n.func_74768_a("magnetLitres", litres);
        n.func_74768_a("magnetMode", mode);
        n.func_74768_a("magnetGrade", grade);
    }
    @Override public void loadNBTData(NBTTagCompound n) {
        super.loadNBTData(n);
        credit = n.func_74763_f("magnetCredit");
        power = n.func_74763_f("magnetPower");
        litres = n.func_74762_e("magnetLitres");
        mode = n.func_74762_e("magnetMode");
        grade = n.func_74762_e("magnetGrade");
    }
}
