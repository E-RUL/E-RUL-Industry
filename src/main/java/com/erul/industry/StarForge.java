package com.erul.industry;

import static gregtech.api.recipe.check.CheckRecipeResultRegistry.ITEM_OUTPUT_FULL;
import static gregtech.api.recipe.check.CheckRecipeResultRegistry.NO_RECIPE;
import static net.minecraft.util.StatCollector.func_74838_a;

import gregtech.api.enums.VoidingMode;
import gregtech.api.interfaces.IOutputBus;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity.SkipGenerateDescription;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.nei.formatter.SimpleSpecialValueFormatter;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import tectech.thing.CustomItemList;
import tectech.thing.metaTileEntity.multi.godforge.MTEMoltenModule;

/** The molten module class is the Godforge's FDIM connection, heat, parallel and power contract. */
@SkipGenerateDescription
public final class StarForge extends MTEMoltenModule {
    static final RecipeMap<?> SHAPING = RecipeMapBuilder.of("erulindustry.recipe.star_shaping")
        .maxIO(2, 1, 0, 0).minInputs(2, 0)
        .neiSpecialInfoFormatter(new SimpleSpecialValueFormatter("GT5U.nei.heat_capacity")).build();
    private final StarDelivery delivery = new StarDelivery();
    private int connectionTicks;

    StarForge(int id) {
        super(id, "erulindustry.star_forge", "Stellar Remnant Shaping Module");
    }

    private StarForge(String name) {
        super(name);
    }

    @Override public StarForge newMetaEntity(IGregTechTileEntity base) {
        return new StarForge(mName);
    }

    @Override public RecipeMap<?> getRecipeMap() {
        return SHAPING;
    }

    @Override public void checkMachine(IGregTechTileEntity base, ItemStack stack, List<StructureError> errors) {
        super.checkMachine(base, stack, errors);
        if (errors.isEmpty()) {
            checkHasInputBus(errors);
            checkHasOutputBus(errors);
        }
    }

    @Override public void connect() {
        super.connect();
        // The live forge refreshes each allowed module every 100 ticks, including across chunk borders.
        connectionTicks = 105;
    }

    @Override public void onPostTick(IGregTechTileEntity base, long tick) {
        if (base.isServerSide() && isConnected() && --connectionTicks <= 0) disconnect();
        super.onPostTick(base, tick);
    }

    @Override public VoidingMode getVoidingMode() {
        return VoidingMode.VOID_NONE;
    }

    @Override public List<IOutputBus> getOutputBusses() {
        return StarDelivery.storage(super.getOutputBusses());
    }

    @Override protected CheckRecipeResult checkProcessing_EM() {
        if (!isConnected() || connectionTicks <= 0 || userUUID == null) return NO_RECIPE;
        if (!delivery.flush(this)) return ITEM_OUTPUT_FULL;
        return super.checkProcessing_EM();
    }

    @Override protected void addClassicOutputs_EM() {
        // Every forming recipe makes one item type. A bus can fill while the paid batch runs.
        if (mOutputItems != null && mOutputItems.length == 1) {
            delivery.finish(this, mOutputItems[0]);
            mOutputItems = null;
        }
        setCurrentRecipeHeat(0);
        super.addClassicOutputs_EM();
    }

    @Override public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        delivery.save(tag);
    }

    @Override public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        disconnect();
        delivery.load(tag);
    }

    @Override public MultiblockTooltipBuilder createTooltip() {
        String front = func_74838_a("gt.mbtt.structure.any_front_shielding_casing");
        return new MultiblockTooltipBuilder().addMachineType(func_74838_a("erulindustry.recipe.star_shaping"))
            .addInfo(func_74838_a("erul.star.shaping"))
            .addInfo(func_74838_a("erul.star.power"))
            .beginStructureBlock(7, 7, 13, false)
            .addController(func_74838_a("gt.mbtt.structure.front_center_4th_layer"))
            .addStructureInfo(func_74838_a("erul.star.attach"))
            .addCasing("16-34", CustomItemList.Godforge_SingularityShieldingCasing.getDisplayName(), false)
            .addCasing("21", CustomItemList.Godforge_MagneticConfinementCasing.getDisplayName(), false)
            .addCasing("20", CustomItemList.Godforge_BoundlessStructureCasing.getDisplayName(), false)
            .addCasing("5", CustomItemList.Godforge_GuidanceCasing.getDisplayName(), false)
            .addCasing("5", CustomItemList.Godforge_HarmonicPhononTransmissionConduit.getDisplayName(), false)
            .addCasing("1", CustomItemList.Godforge_StellarEnergySiphonCasing.getDisplayName(), false)
            .addInputBus("1+", front, 1).addOutputBus("1+", front, 1).toolTipFinisher();
    }
}
