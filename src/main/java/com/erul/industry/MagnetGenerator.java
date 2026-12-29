package com.erul.industry;

import static com.erul.industry.MagnetFuel.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;

import appeng.api.networking.IGrid;
import appeng.me.GridAccessException;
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
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.objects.ItemData;
import gregtech.api.util.GTUtility;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;
import gregtech.common.tileentities.machines.MTEHatchInputME;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

public final class MagnetGenerator extends IndustryController<MagnetGenerator> implements ISurvivalConstructable {
    static final int ID = 31908;
    static ItemStack controller;
    int core, coil, recovery;
    private long extra, base;
    private MTEHatchDynamo output;
    private String status = "待机";
    private String assimilation = "";
    private long credit, power, delivered;
    private int litres, mode, grade, warmup;
    private long activeAt = -100;
    // Only live between GT's start and end callbacks, before a batch can run.
    private boolean checkingInputs;
    private int metalWeight, pendingMEWeight, paidMetalUnits;
    private int pendingPlasma, pendingAdditive;
    private FluidStack additive;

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
            .addStructureInfo("投影器 1～6 个选总等级，核心、线圈、回收器可分信道。")
            .addStructureInfo("尾端六只回收装置可混装，逐只更换提升回收率。")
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
    @Override public void construct(ItemStack s, boolean hints) { buildPiece("main", MagnetShape.settings(s), hints, 12, 12, 0); }
    @Override public int survivalConstruct(ItemStack s, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece("main", MagnetShape.settings(s), 12, 12, 0, budget, env, false, false);
    }
    private int flow(int fuelGrade) {
        return flowRates(fuelGrade)[tier()];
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
        coil = core = recovery = 0;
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
        for (MTEHatchInputBus bus : mInputBusses) bus.mRecipeMap = null;
    }
    int tier() { return coil > 0 && recovery >= 6 ? core : 0; }
    long heat(int g) {
        int efficiency = coil == 3 ? 100 : coil == 2 ? 80 : 50;
        // Six independent receivers. Every step adds 1/48 of the fully recovered energy.
        return (long)HEAT[g] * efficiency * (18 + recovery) / 4800;
    }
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
    @Override public void startRecipeProcessing() {
        super.startRecipeProcessing();
        checkingInputs = true;
    }

    @Override public void endRecipeProcessing() {
        try {
            super.endRecipeProcessing();
        } finally {
            // A combined hatch commits items and fluids separately. Account for each receipt,
            // including a partial extraction followed by a GT shutdown.
            if (pendingMEWeight > 0 || pendingPlasma > 0 || pendingAdditive > 0) settleShortfall();
            checkingInputs = false;
            pendingMEWeight = pendingPlasma = pendingAdditive = 0;
            additive = null;
        }
    }

    private void settleShortfall() {
        litres -= pendingPlasma;
        base = heat(grade) * litres;
        long bonus = 0;
        if (mode == 21 && paidMetalUnits > 0) {
            // Cap the paid mix at what the extracted plasma supports. Multiply the remainder
            // separately to avoid long overflow and round only once for the entire batch.
            int supported = Math.min(paidMetalUnits, litres * 9 / PLASMA_PER_INGOT);
            long value = heat(grade) * PLASMA_PER_INGOT * (metalWeight - pendingMEWeight);
            long divisor = 900L * paidMetalUnits;
            bonus = value / divisor * supported + value % divisor * supported / divisor;
        } else if (mode == 20 && additive != null) {
            Supplement s = supplement(additive.getFluid(), grade, tier());
            int supported = Math.min(additive.amount - pendingAdditive, s.limit(litres, heat(grade), Long.MAX_VALUE));
            bonus = s.energy(supported, heat(grade));
        }
        setCredit(bonus);
        status = assimilation = "ME 扣料不足，按实扣结算";
        func_70296_d();
    }

    public void confirmMEFluid(Fluid fluid, long amount) {
        if (fluid == Industry.WILDFIRE[3 + grade]) {
            pendingPlasma -= (int) Math.min(pendingPlasma, amount);
        } else if (additive != null && fluid == additive.getFluid()) {
            pendingAdditive -= (int) Math.min(pendingAdditive, amount);
        }
    }

    // Use GT's own hatch drain contract, keeping the ME portion separate until endRecipeProcessing.
    private int draw(FluidStack request, boolean fuel) {
        int initial = request.amount;
        Set<IGrid> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (MTEHatchInput hatch : GTUtility.validMTEList(mInputHatches)) {
            IGrid network = null;
            if (hatch instanceof MTEHatchInputME) {
                if (!checkingInputs) continue;
                try {
                    network = ((MTEHatchInputME) hatch).getProxy().getGrid();
                } catch (GridAccessException offline) {
                    continue;
                }
                if (network == null || seen.contains(network)) continue;
            }
            setHatchRecipeMap(hatch);
            FluidStack taken = hatch.drain(ForgeDirection.UNKNOWN, request, true);
            if (taken == null || taken.amount <= 0 || taken.getFluid() != request.getFluid()) continue;
            if (network != null) {
                seen.add(network);
                if (fuel) pendingPlasma += taken.amount;
                else pendingAdditive += taken.amount;
            }
            request.amount -= taken.amount;
            if (request.amount <= 0) break;
        }
        return initial - request.amount;
    }

    // Weight is the number of ninths of an ingot times its percentage. Round once for the entire batch.
    private long metalEnergy(int weight) {
        return heat(grade) * PLASMA_PER_INGOT * weight / 900;
    }

    public void confirmMEItem(ItemStack extracted) {
        if (pendingMEWeight == 0) return;
        ItemData data = commodity(extracted);
        if (data == null) return;
        int units = ninths(data) * extracted.field_77994_a;
        paidMetalUnits += units;
        int weight = units * price(data.mMaterial.mMaterial);
        pendingMEWeight = Math.max(0, pendingMEWeight - weight);
    }

    private static boolean firstNetworkView(MTEHatchInputBusME bus, ItemStack stack,
            Map<IGrid, Set<GTUtility.ItemId>> seen) {
        try {
            IGrid grid = bus.getProxy().getGrid();
            return seen.computeIfAbsent(grid, k -> new HashSet<>()).add(GTUtility.ItemId.createNoCopy(stack));
        } catch (GridAccessException offline) {
            return false;
        }
    }

    private long assimilateMetal(long budget) {
        int remaining = litres * 9 / PLASMA_PER_INGOT;
        long limit = (Math.min(2 * base, budget) * 900 + 899) / (heat(grade) * PLASMA_PER_INGOT);
        metalWeight = paidMetalUnits = 0;
        if (remaining == 0) return skip("完全激发不足一粒用量");
        if (limit == 0) return skip("动力仓同化余量不足");
        assimilation = mInputBusses.isEmpty() ? "请接入物品输入总线" : "等待无 NBT 金属粒、锭或块";
        // Multiple stocking buses on one grid expose aliases of the same items.
        Map<IGrid, Set<GTUtility.ItemId>> seen = new IdentityHashMap<>();
        for (MTEHatchInputBus bus : mInputBusses) {
            if (!bus.isValid() || bus instanceof MTEHatchCraftingInputME) continue;
            MTEHatchInputBusME me = bus instanceof MTEHatchInputBusME ? (MTEHatchInputBusME) bus : null;
            if (me != null && !checkingInputs) continue;
            // Only the GT stocking bus has a manual slot. GTNR exposes 48 network slots,
            // a circuit and catalyst displays. Slot zero is a real network slot during processing.
            int manual = me != null && me.isValidSlot(me.getManualSlot())
                ? MTEHatchInputBusME.SLOT_COUNT + me.getManualSlot() : -1;
            for (int slot = 0; slot < bus.func_70302_i_(); slot++) {
                if (remaining == 0 || metalWeight >= limit) return metalEnergy(metalWeight);
                boolean network = me != null && slot != manual;
                if (me == null && (!bus.isValidSlot(slot) || slot == bus.getCircuitSlot())) continue;
                if (network && me.getSlotConfig(slot) == null) continue;
                ItemStack input = bus.func_70301_a(slot);
                if (network && (input == null || input.field_77994_a <= 0)) {
                    if (metalWeight == 0) assimilation = "ME 无可提取库存";
                    continue;
                }
                ItemData item = commodity(input);
                if (item == null) {
                    if (input != null && metalWeight == 0) assimilation = "需无 NBT 金属粒、锭或块";
                    continue;
                }
                if (network && !firstNetworkView(me, input, seen)) continue;
                int units = ninths(item);
                int weight = units * price(item.mMaterial.mMaterial);
                if (units > remaining) {
                    if (metalWeight == 0) assimilation = "完全激发不足，换用小件";
                    continue;
                }
                int count = (int) Math.min(Math.min(input.field_77994_a, remaining / units), (limit - metalWeight) / weight);
                if (count <= 0) {
                    assimilation = "动力仓同化余量不足";
                    continue;
                }
                ItemStack taken = bus.func_70298_a(slot, count);
                if (taken == null || taken.field_77994_a <= 0) continue;
                remaining -= units * taken.field_77994_a;
                metalWeight += weight * taken.field_77994_a;
                if (network) pendingMEWeight += weight * taken.field_77994_a;
                else paidMetalUnits += units * taken.field_77994_a;
                assimilation = remaining >= units && limit - metalWeight < weight
                    ? "动力仓同化余量不足" : "电路 21 · 金属同化";
            }
        }
        return metalEnergy(metalWeight);
    }

    private long skip(String reason) {
        assimilation = reason;
        return 0;
    }

    private long assimilate(List<FluidStack> fluids, long budget) {
        mode = circuit();
        if (mode != 20 && mode != 21) return skip("金属需主控电路 21 · 流体 20");
        if (mode == 21 && tier() != 6) return skip("金属同化需要 VI 核心");
        if (mode == 21 && grade != 2) return skip("金属同化需要完全激发");
        if (budget <= 0) return skip("动力仓无同化余量");
        if (mode == 21) return assimilateMetal(budget);
        assimilation = "电路 20 · 等待可用流体";
        for (FluidStack f : fluids) {
            Supplement s = supplement(f.getFluid(), grade, tier());
            if (s == null || f.amount <= 0) continue;
            int amount = s.limit(litres, heat(grade), budget);
            if (amount <= 0) {
                assimilation = "动力仓余量或燃料不足";
                continue;
            }
            int paid = draw(new FluidStack(f, amount), false);
            if (paid > 0) {
                additive = new FluidStack(f, paid);
                assimilation = "电路 20 · 流体同化";
                return s.energy(paid, heat(grade));
            }
        }
        return 0;
    }

    private void setCredit(long bonus) {
        if (bonus == 0) mode = 0;
        extra = bonus;
        credit = base + extra;
        power = (credit + 19) / 20;
    }
    @Override protected boolean shouldCheckRecipeThisTick(long tick) {
        return tick % 10 == 0 || super.shouldCheckRecipeThisTick(tick);
    }
    @Override public CheckRecipeResult checkProcessing() {
        if (mMaxProgresstime > 0 || tier() <= 0 || !getBaseMetaTileEntity().isAllowedToWork()) return NO_RECIPE;
        long budget = Math.min(Long.MAX_VALUE / 20, room()) * 20;
        if (budget == 0) { status = "动力仓已满或未绑定"; return NO_RECIPE; }
        if (credit == 0) {
            List<FluidStack> fluids = getStoredFluids();
            status = "等待野火等离子体";
            mode = 0;
            for (FluidStack f : fluids) {
                int g = grade(f);
                if (g < 0 || f.amount <= 0) continue;
                if (g >= coil) { status = "需要更高等级的线圈"; continue; }
                int requested = (int)Math.min(flow(g), Math.max(1, budget / heat(g)));
                litres = draw(plasma(g, requested), true);
                if (litres <= 0) continue;
                grade = g;
                base = litres * heat(g);
                setCredit(assimilate(fluids, budget - base));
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
                PlantSignal.machine(b, 4, load(), mode + 32 * ((recovery - 6) / 8), warmup);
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
    // Fuel throughput, independent of the supplementary energy multiplier.
    private int load() {
        if (delivered == 0 || tier() == 0) return 0;
        return (int)Math.min(100, Math.round(100.0 * litres * delivered / power / flow(grade)));
    }
    private String rate() {
        return String.format(java.util.Locale.ROOT, "%,d", delivered) + " EU/t";
    }
    boolean consoleProducing() { return mMachine && isAllowedToWork() && delivered > 0; }
    int consoleLoad() { return consoleProducing() ? load() : 0; }
    String consoleStatus() {
        if (!mMachine || !isAllowedToWork()) return shortStatus();
        if (!loaded(getBaseMetaTileEntity())) return StatCollector.func_74838_a("erulindustry.structure.unloaded");
        return status;
    }
    String[] consoleLines() {
        long actual = consoleProducing() ? delivered : 0;
        boolean batch = credit > 0 || actual > 0;
        double flowRate = power == 0 ? 0 : litres * (double)actual / power;
        long voltage = output == null || !output.isValid() ? 0 : output.maxEUOutput();
        String amps = voltage <= 0 ? "—" : String.format(java.util.Locale.ROOT, "%.2f A", (double)actual / voltage);
        return new String[] {
            String.format(java.util.Locale.ROOT, "%,d EU/t  ·  %s", actual, amps),
            String.format(java.util.Locale.ROOT, "%d%%  ·  %.1f L/s", consoleLoad(), flowRate),
            StatCollector.func_74837_a("erul.console.credit", String.format(java.util.Locale.ROOT, "%,d", credit)),
            batch && base > 0 ? StatCollector.func_74837_a("erul.console.bonus",
                String.format(java.util.Locale.ROOT, "%.2f%%", 100.0 * extra / base)) : "",
            batch ? assimilation : "",
            batch && grade >= 0 && grade < HEAT.length ? plasma(grade, litres).getLocalizedName() + "  ·  " + litres + " L" : "",
            mMachine ? StatCollector.func_74837_a("erul.console.headroom", String.format(java.util.Locale.ROOT, "%,d", room())) : ""
        };
    }
    @Override protected String shortStatus() {
        if (!mMachine) return "结构未成型";
        if (!getBaseMetaTileEntity().isAllowedToWork()) return "已停机";
        if (delivered == 0) return status;
        return "核心 " + core + " · 线圈 " + coil + " · 回收 " + recovery + "/30 · " + load() + "% · " + rate();
    }
    private String report() {
        long voltage = output == null ? 1 : Math.max(1, Math.min(2147483640L, output.maxEUOutput()));
        double flowRate = power == 0 ? 0 : litres * (double)delivered / power;
        return String.format(java.util.Locale.ROOT,
            "核心 %d · 线圈 %d · 回收 %d/30\n负荷 %d%% · %.1f L/s\n同化 +%.2f%% · %.2f A%s\n%s\n%s\n待发 %s EU",
            core, coil, recovery, load(), flowRate, base == 0 ? 0 : 100.0 * extra / base,
            (double)delivered / voltage, voltage == 2147483640L ? " MAX" : "",
            delivered == 0 && credit == 0 || assimilation.isEmpty() ? status : assimilation,
            rate(), String.format(java.util.Locale.ROOT, "%,d", credit));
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
        n.func_74772_a("magnetExtra", extra);
        n.func_74772_a("magnetBase", base);
        n.func_74772_a("magnetCredit", credit);
        n.func_74772_a("magnetPower", power);
        n.func_74768_a("magnetLitres", litres);
        n.func_74768_a("magnetMode", mode);
        n.func_74768_a("magnetGrade", grade);
        n.func_74778_a("magnetAssimilation", assimilation);
    }
    @Override public void loadNBTData(NBTTagCompound n) {
        super.loadNBTData(n);
        extra = n.func_74763_f("magnetExtra");
        base = n.func_74763_f("magnetBase");
        credit = n.func_74763_f("magnetCredit");
        power = n.func_74763_f("magnetPower");
        litres = n.func_74762_e("magnetLitres");
        mode = n.func_74762_e("magnetMode");
        grade = n.func_74762_e("magnetGrade");
        assimilation = n.func_74779_i("magnetAssimilation");
    }
}
