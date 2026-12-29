package com.erul.industry;

import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.enums.TierEU.RECIPE_UV;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.*;
import static com.erul.industry.IndustryAssembly.line;
import static com.erul.industry.IndustryAssembly.metal;
import static com.erul.industry.UVLayout.HALF_WIDTH;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.isAir;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.dreammaster.item.NHItemList;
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
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.MultiblockTooltipBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import static gregtech.api.casing.Casings.*;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.util.GTStructureUtility.*;
import static com.erul.industry.EdenRecipes.recipe;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTRecipe;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;

public final class UVController extends IndustryController<UVController> implements ISurvivalConstructable {
    private static final RecipeMap<?> RESONANCE = RecipeMapBuilder.of("erulindustry.recipe.resonance")
        .maxIO(1,0,0,0).minInputs(1,0).build();
    private static final RecipeMap<?> INDUCTION = RecipeMapBuilder.of("erulindustry.recipe.induction")
        .maxIO(1,1,1,0).minInputs(1,1).build();
    private static final int PERCENT = VeilField.MAX / 100;
    private static final int HES_GATE = 15, AUS_GATE = 35;
    private static final int CHARGE_EU = 524288, HOLD_EU = 32768, INDUCTION_EU = 262144;
    private static GTRecipe excitation;
    private String state = "idle";
    private int parallel, threshold;
    private long lastPaidTick = -1;
    private final SubspaceBlocks.Front face;

    static void register() {
        for (int id = 31906; id <= 31907; id++) {
            if (GregTechAPI.METATILEENTITIES[id] != null) throw new IllegalStateException("Occupied UV ID " + id);
        }
        new UVController(31906, "erulindustry.veil_resonator", "Veil Resonator", SubspaceBlocks.Front.RESONATOR);
        new UVController(31907, "erulindustry.void_inducer", "Void Matter Inducer", SubspaceBlocks.Front.INDUCER);
    }

    private UVController(int id, String name, String title, SubspaceBlocks.Front face) {
        super(id, name, title);
        this.face = face;
    }
    private UVController(String name, SubspaceBlocks.Front face) {
        super(name);
        this.face = face;
    }
    @Override public UVController newMetaEntity(IGregTechTileEntity base) { return new UVController(mName, face); }

    static void recipes() {
        // Both machines precede the first Hes, Aus and deep-space alloy.
        line(GregTechAPI.METATILEENTITIES[31906].getStackForm(1), Industry.Part.WILDFIRE_EGG.stack(),
            RECIPE_UV, 900, 16, 180,
            new FluidStack[]{SolderingAlloy.getMolten(2304), Polybenzimidazole.getMolten(1152),
                Helium.getGas(4000), SuperCoolant.getFluid(2000)},
            Hull_UV.get(1), Field_Generator_UV.get(4), Emitter_UV.get(4), Electric_Motor_UV.get(4),
            Sensor_UV.get(2), NHItemList.CircuitUV.get(4), Europium.getPlates(8), metal("ringOsmiridium", 16),
            metal("wireGt01SuperconductorUV", 16), metal("foilPolybenzimidazole", 32),
            Circuit_Chip_UHPIC.get(8), Industry.Part.WILDFIRE_EGG.stack());
        line(GregTechAPI.METATILEENTITIES[31907].getStackForm(1), Industry.Part.WILDFIRE_SHARD.stack(),
            RECIPE_UV, 900, 24, 240,
            new FluidStack[]{SolderingAlloy.getMolten(2304), Lubricant.getFluid(2000),
                Argon.getGas(4000), SuperCoolant.getFluid(2000)},
            Hull_UV.get(1), Field_Generator_UV.get(2), Sensor_UV.get(4), Electric_Pump_UV.get(4),
            Emitter_UV.get(2), Robot_Arm_UV.get(2), NHItemList.CircuitUV.get(4), NaquadahAlloy.getPlates(8),
            metal("ringOsmiridium", 16), metal("wireGt01SuperconductorUV", 16), metal("foilPolytetrafluoroethylene", 32),
            Circuit_Chip_UHPIC.get(8), Industry.Part.WILDFIRE_EGG.stack());
        // The installed controller is the catalyst. Each paid tick acts on the nine field cells.
        excitation = recipe(GregTechAPI.METATILEENTITIES[31906].getStackForm(0)).duration(20).eut(CHARGE_EU)
            .setNEIDesc(text("nei.charge"), text("nei.hold"))
            .addTo(RESONANCE).iterator().next();
        for (int i=0; i<2; i++) {
            boolean first = i == 0;
            int gate = first ? HES_GATE : AUS_GATE;
            recipe(first ? Tungsten.getDust(4) : Gold.getDust(4))
                .fluidInputs(first ? Helium.getGas(1000) : Argon.getGas(1000))
                .itemOutputs((first ? SubspaceMetals.hes : SubspaceMetals.aus).get(OrePrefixes.dust, 2))
                .duration(400).eut(INDUCTION_EU).specialValue(gate)
                .setNEIDesc(text("nei.gate", gate + "%"), text("nei.parallel"))
                .addTo(INDUCTION);
        }
    }
    private boolean resonance() { return face == SubspaceBlocks.Front.RESONATOR; }
    @Override public RecipeMap<?> getRecipeMap() { return resonance() ? RESONANCE : INDUCTION; }
    @Override public ITexture[] getTexture(IGregTechTileEntity b, ForgeDirection side, ForgeDirection front,
            int color, boolean active, boolean redstone) {
        return new ITexture[]{side == front ? face.texture(active) : UVMachineCasing.getCasingTexture()};
    }
    private static String text(String key, Object... args) {
        String name = "erul.uv." + key;
        return args.length == 0 ? StatCollector.func_74838_a(name) : StatCollector.func_74837_a(name, args);
    }

    @Override protected MultiblockTooltipBuilder createTooltip() {
        boolean field = resonance();
        int[] parts = new int[128];
        for (String[] layer : layers(field)) for (String row : layer) {
            for (int i = 0; i < row.length(); i++) parts[row.charAt(i)]++;
        }
        return new MultiblockTooltipBuilder().addInfo(text(field ? "resonator" : "inducer"))
            .beginStructureBlock(2 * HALF_WIDTH + 1, top() + 1, 2 * UVLayout.halfDepth(field) + 1, true)
            .addController(text("controller"))
            .addStructureInfo(text(field ? "coverage" : "location"))
            .addStructureInfo(text("ports", parts['U']))
            .addStructureInfo(text(field ? "fieldHatches" : "processHatches"))
            .addStructureInfo(text("shells", parts['P'], parts['E']))
            .addStructureInfo(text("frames", parts['N'], parts['O']))
            .addStructureInfo(text("coils", parts['C'], parts['K']))
            .addStructureInfo(text("glass", parts['G']))
            .addStructureHint(text(field ? "powerHint" : "processHint"), 1).toolTipFinisher();
    }

    static String[][] layers(boolean field) { return UVLayout.layers(field); }

    private static boolean eligible(ItemStack stack) {
        int id = stack.func_77960_j();
        if (id < 0 || id >= GregTechAPI.METATILEENTITIES.length) return false;
        gregtech.api.interfaces.metatileentity.IMetaTileEntity part = GregTechAPI.METATILEENTITIES[id];
        if (Energy.matchesHatch(part) || ExoticEnergy.matchesHatch(part))
            return part instanceof MTEHatch && ((MTEHatch)part).mTier >= 8;
        return true;
    }

    private static IStructureDefinition<UVController> build(boolean field) {
        gregtech.api.util.HatchElementBuilder<UVController> h = buildHatchAdder(UVController.class);
        if (field) h.atLeast(Energy.or(ExoticEnergy));
        else h.atLeast(Energy.or(ExoticEnergy), InputBus, InputHatch, OutputBus);
        h.hatchItemFilterAnd(machine -> UVController::eligible);
        return StructureDefinition.<UVController>builder().addShape("main", layers(field))
            .addElement('U', previewCasing(h).casingIndex(UVMachineCasing.getTextureId()).hint(1)
                .hint(() -> text(field ? "powerHint" : "processHint"))
                .buildAndChain(UVMachineCasing.getBlock(), UVMachineCasing.getBlockMeta()))
            .addElement('P', FusionMachineCasingMKII.asElement())
            .addElement('E', EuropiumReinforcedRadiationProofMachineCasing.asElement())
            .addElement('N', ofFrame(NaquadahAlloy))
            .addElement('O', ofFrame(Osmiridium))
            .addElement('C', FusionCoilBlock.asElement())
            .addElement('K', NaquadahAlloyCoilBlock.asElement())
            .addElement('G', ofBlock(bartworks.API.BorosilicateGlass.getGlassBlock(), 5))
            .addElement('X', isAir()).build();
    }

    private static class Shapes {
        static final IStructureDefinition<UVController> FIELD = build(true), INDUCER = build(false);
    }
    @Override public IStructureDefinition<UVController> getStructureDefinition() { return resonance() ? Shapes.FIELD : Shapes.INDUCER; }
    private int top() { return UVLayout.top(resonance()); }
    @Override public void construct(ItemStack s, boolean hints) { buildPiece("main", s, hints, HALF_WIDTH, top(), 0); }
    @Override public int survivalConstruct(ItemStack s, int budget, ISurvivalBuildEnvironment env) {
        return mMachine ? -1 : survivalBuildPiece("main", s, HALF_WIDTH, top(), 0, budget, env, false, false);
    }
    @Override protected IAlignmentLimits getInitialAlignmentLimits() {
        return (f, r, m) -> f.offsetY == 0 && f != ForgeDirection.UNKNOWN && r.ordinal() == 0 && m.ordinal() == 0;
    }
    @Override public boolean getDefaultHasMaintenanceChecks() { return false; }
    @Override public boolean supportsVoidProtection() { return true; }
    @Override public gregtech.api.enums.VoidingMode getVoidingMode() { return gregtech.api.enums.VoidingMode.VOID_NONE; }
    @Override public boolean isCorrectMachinePart(ItemStack s) { return true; }
    @Override public boolean checkMachine(IGregTechTileEntity b, ItemStack s) {
        List<StructureError> errors = new ArrayList<>();
        checkMachine(b, s, errors);
        return errors.isEmpty();
    }
    @Override public void checkMachine(IGregTechTileEntity b, ItemStack s, List<StructureError> errors) {
        if (!checkPiece("main", HALF_WIDTH, top(), 0, errors)) return;
        List<MTEHatch> energy = getExoticAndNormalEnergyHatchList();
        if (energy.isEmpty()) errors.add(StructureErrors.missingHatch(Energy));
        else if (energy.stream().noneMatch(h -> h.mTier >= 8)) errors.add(StructureErrors.energyHatchTierTooLow(8));
        if (!resonance()) {
            checkHatchMin(errors, InputBus, 1);
            checkHatchMin(errors, InputHatch, 1);
            checkHatchMin(errors, OutputBus, 1);
        }
    }
    private int level() {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        if (b == null || b.getWorld() == null || b.getWorld().field_72995_K) return 0;
        return VeilField.get(b.getWorld()).level(b.getXCoord() >> 4,b.getZCoord() >> 4,b.getWorld().func_82737_E());
    }
    static int capacity(int level) {
        if (level >= VeilField.MAX) return 8;
        if (level >= 75 * PERCENT) return 4;
        return level >= 50 * PERCENT ? 2 : 1;
    }

    private static int fieldCost(IGregTechTileEntity b) {
        VeilField field = VeilField.get(b.getWorld());
        boolean full = field.saturated(b.getXCoord() >> 4, b.getZCoord() >> 4, b.getWorld().func_82737_E());
        return full ? HOLD_EU : excitation.mEUt;
    }

    private boolean powered(long cost) {
        for (MTEHatch h : getExoticAndNormalEnergyHatchList()) {
            if (h.isValid()) cost -= h.getBaseMetaTileEntity().getStoredEU();
            if (cost <= 0) return true;
        }
        state = "power";
        return false;
    }
    @Override protected boolean shouldCheckRecipeThisTick(long tick) {
        return tick % 20 == 0 || super.shouldCheckRecipeThisTick(tick);
    }
    @Override public CheckRecipeResult checkProcessing() {
        if (mMaxProgresstime > 0 || !getBaseMetaTileEntity().isAllowedToWork()) return NO_RECIPE;
        parallel = threshold = 0;
        lEUt = 0;
        mEfficiency = mEfficiencyIncrease = 10000;
        if (resonance()) {
            state = "idle";
            if (!excitation.mEnabled) return NO_RECIPE;
            int cost = fieldCost(getBaseMetaTileEntity());
            if (!powered(cost)) return insufficientPower(cost);
            lEUt = -cost;
            mMaxProgresstime = excitation.mDuration;
            state = cost == HOLD_EU ? "holding" : "charging";
            return SUCCESSFUL;
        }
        int local = level();
        state = "inputs";
        ItemStack[] items = getStoredInputs().toArray(new ItemStack[0]);
        FluidStack[] fluids = getStoredFluids().toArray(new FluidStack[0]);
        for (GTRecipe r : INDUCTION.getAllRecipes()) {
            if (!r.mEnabled || r.mFakeRecipe || !r.isRecipeInputEqual(false, false, 1, fluids, items)) continue;
            if (local < r.mSpecialValue * PERCENT) {
                if (!"output".equals(state)) {
                    threshold = r.mSpecialValue;
                    state = "low";
                }
                continue;
            }
            threshold = r.mSpecialValue;
            if (!powered(r.mEUt)) return insufficientPower(r.mEUt);
            for (int count = capacity(local); count > 0; count--) {
                if (!r.isRecipeInputEqual(false, false, count, fluids, items)) continue;
                ItemStack result = r.mOutputs[0].func_77946_l();
                result.field_77994_a *= count;
                if (!canOutputAll(new ItemStack[]{result})) { state = "output"; continue; }
                if (!r.isRecipeInputEqual(true, false, count, fluids, items)) return NO_RECIPE;
                updateSlots();
                parallel = count;
                mOutputItems = new ItemStack[]{result};
                lEUt = -r.mEUt;
                mMaxProgresstime = r.mDuration;
                state = "inducing";
                return SUCCESSFUL;
            }
        }
        return "output".equals(state) ? ITEM_OUTPUT_FULL : NO_RECIPE;
    }

    @Override public boolean onRunningTick(ItemStack stack) {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        if (!b.isAllowedToWork()) return false;
        long now = b.getWorld().func_82737_E();
        if (resonance()) {
            lEUt = -fieldCost(b);
            state = lEUt == -HOLD_EU ? "holding" : "charging";
        } else {
            if (level() < threshold * PERCENT) { state = "low"; return false; }
            if (mProgresstime + 1 >= mMaxProgresstime && !canOutputAll(mOutputItems)) {
                state = "output";
                return false;
            }
            state = "inducing";
        }
        if (!powered(getActualEnergyUsage()) || !super.onRunningTick(stack)) {
            state = "power";
            return false;
        }
        lastPaidTick = now;
        if (resonance()) VeilField.get(b.getWorld()).excite(b.getXCoord() >> 4, b.getZCoord() >> 4, now);
        if (now % 8 == 0) PlantSignal.machine(b, resonance() ? 5 : 6, level() / PERCENT, parallel, threshold == AUS_GATE ? 1 : 0);
        return true;
    }

    @Override protected String shortStatus() {
        if (!mMachine) return text("incomplete");
        return text(getBaseMetaTileEntity().isAllowedToWork() ? state : "off");
    }

    private static String percent(int level) {
        // A decaying field one unit below a gate must not round back up to that gate.
        return String.format(Locale.ROOT, "%.2f%%", (level * 100 / PERCENT) / 100.0);
    }

    String[] consoleLines() {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        if (b == null || b.getWorld() == null || !b.isServerSide()) return new String[0];
        int local = level();
        String environment = text("local", percent(local));
        if (resonance()) {
            int full = 0, lowest = VeilField.MAX;
            VeilField field = VeilField.get(b.getWorld());
            long now = b.getWorld().func_82737_E();
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int value = field.level((b.getXCoord() >> 4) + dx, (b.getZCoord() >> 4) + dz, now);
                if (value == VeilField.MAX) full++;
                lowest = Math.min(lowest, value);
            }
            int cost = full == 9 ? HOLD_EU : excitation.mEUt;
            return new String[]{shortStatus(), text("demand", String.format(Locale.ROOT, "%,d", cost)), environment,
                text("lowest", percent(lowest)), text("saturated", full), text("maintenance")};
        }
        boolean batch = mMaxProgresstime > 0 && mOutputItems != null && mOutputItems.length > 0 && mOutputItems[0] != null;
        int gate = threshold == 0 ? HES_GATE : threshold;
        int limit = local < gate * PERCENT ? 0 : capacity(local);
        String target = threshold == 0 ? text("gates") : text("gate", threshold + "%");
        long cost = batch ? -lEUt : INDUCTION_EU;
        ItemStack product = batch ? mOutputItems[0] : null;
        boolean moving = batch && mMachine && b.isAllowedToWork() && "inducing".equals(state)
            && lastPaidTick >= 0 && b.getWorld().func_82737_E() - lastPaidTick <= 1;
        double rate = moving ? product.field_77994_a * 20.0 / mMaxProgresstime : 0;
        return new String[]{shortStatus(), text("demand", String.format(Locale.ROOT, "%,d", cost)), environment,
            target, text("parallel", batch ? parallel : 0, limit),
            batch ? text("product", product.func_82833_r(), product.field_77994_a) : "",
            text("rate", String.format(Locale.ROOT, "%.2f", rate))};
    }

    private String report() { return String.join("\n", consoleLines()); }
    @Override protected MTEMultiBlockBaseGui<?> getGui() {
        return new MTEMultiBlockBaseGui<UVController>(this) {
            @Override protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel panel) {
                ListWidget<IWidget, ?> terminal = super.createTerminalTextWidget(sync, panel);
                StringSyncValue readings = new StringSyncValue(multiblock::report);
                sync.syncValue("erulUV", readings);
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
        n.func_74768_a("veilGate",threshold);
        n.func_74768_a("veilCount",parallel);
    }
    @Override public void loadNBTData(NBTTagCompound n) {
        super.loadNBTData(n);
        threshold = n.func_74762_e("veilGate");
        parallel = n.func_74762_e("veilCount");
    }
}
