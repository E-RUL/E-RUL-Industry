package com.erul.industry;

import static gregtech.api.util.GTRecipeConstants.EU_MULTIPLIER;
import static gtnhlanth.api.recipe.LanthanidesRecipeMaps.TARGET_CHAMBER_METADATA;

import gregtech.api.enums.Element;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gtnhlanth.api.recipe.LanthanidesRecipeMaps;
import gtnhlanth.common.beamline.Particle;
import gtnhlanth.common.tileentity.recipe.beamline.TargetChamberMetadata;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.apache.logging.log4j.LogManager;

/** 微纳与聚变。注册时固定表的身份，待 GT 靶室、材料和燃料表齐全后再填表。 */
final class StellarProcesses {
    private static final RecipeMap<?> EXPOSURE = RecipeMapBuilder.of("erulindustry.recipe.exposure")
        .maxIO(2, 1, 0, 0).minInputs(1, 0).useSpecialSlot().frontend(StellarProcessesFrontend::new).build();
    private static final RecipeMap<?> PLASMA = RecipeMapBuilder.of("erulindustry.recipe.plasma")
        .maxIO(1, 0, 1, 1).minInputs(0, 0).frontend(StellarProcessesFrontend::new).build();
    private static boolean published;

    private StellarProcesses() {}

    static RecipeMap<?> exposure() { return EXPOSURE; }
    static RecipeMap<?> plasma() { return PLASMA; }
    static RecipeMap<?> mixer() { return RecipeMaps.transcendentPlasmaMixerRecipes; }

    // 对应 GT 超维度等离子搅拌机的整批无线预付。交给主控乘并行并纳入同一次开工事务。
    static BigInteger mixerCost(GTRecipe recipe) {
        if (recipe == null || recipe.mEUt <= 0 || recipe.mDuration <= 0) return BigInteger.ZERO;
        int factor = recipe.getMetadataOrDefault(EU_MULTIPLIER, 10);
        if (factor <= 0) return BigInteger.ZERO;
        return BigInteger.valueOf((long) recipe.mEUt * recipe.mDuration).multiply(BigInteger.valueOf(factor));
    }

    static void publish() {
        if (published) return;
        int skipped = 0;
        for (GTRecipe source : LanthanidesRecipeMaps.targetChamberRecipes.getAllRecipes()) {
            if (source.mEnabled && !source.mFakeRecipe && !source.mHidden && !expose(source)) skipped++;
        }
        // GT 原生转子最高基础伤害为 7.5，紧配等离子效率为 (13 + 工具等级) / 10。
        // 取严格更高的整数倍率。按整套注册材料的最高等级计算，包含其它模组追加的转子材质。
        int multiplier = 5;
        for (Materials material : Materials.getAll()) {
            multiplier = Math.max(multiplier, 1 + (13 + material.mToolQuality) / 10);
        }
        Set<GTUtility.ItemId> dusts = new HashSet<>();
        Set<Fluid> fluids = new HashSet<>();
        for (Materials material : Materials.getAll()) {
            // 仅普通元素及其同位素，保留虚构元素、合金、专用燃料与终局材料原有工艺门槛。
            Element element = material.mElement;
            if (element == null || element == Element._NULL || element.ordinal() > Element.Og.ordinal()
                    || material.mMaterialInto != material || !registered(material.mPlasma)) continue;
            GTRecipe fuel = RecipeMaps.plasmaFuels.getBackend().findFuel(material.mPlasma);
            // 未列为燃料时沿用 GT ProcessingCell 的缺省热值。
            long fuelValue = fuel != null && fuel.mSpecialValue > 0 ? fuel.mSpecialValue
                : Math.max(1L, material.getMass()) * 1024L;
            long heat = multiplier * fuelValue;
            ItemStack dust = material.getDust(1);
            if (GTUtility.isStackValid(dust) && dust.field_77994_a == 1 && dusts.add(GTUtility.ItemId.create(dust))) {
                ionize(GTRecipeBuilder.builder().itemInputs(dust), material.getPlasma(144), heat);
            }
            liquid(fluids, material, material.getMolten(144), heat);
            liquid(fluids, material, material.getGas(1000), heat);
            liquid(fluids, material, material.getFluid(1000), heat);
        }
        published = true;
        LogManager.getLogger("erulindustry").info("微纳束流曝光 {} 张，跳过 {} 张，聚变物质等离子化 {} 张",
            EXPOSURE.getAllRecipes().size(), skipped, PLASMA.getAllRecipes().size());
    }

    private static boolean expose(GTRecipe source) {
        TargetChamberMetadata beam = source.getMetadata(TARGET_CHAMBER_METADATA);
        if (beam == null || beam.particleID < 0 || beam.particleID >= Particle.VALUES.length || beam.amount <= 0
                || source.mEUt <= 0 || source.mDuration <= 0 || source.mInputs.length == 0
                || source.mOutputs.length != 1 || !GTUtility.isStackValid(source.mOutputs[0])
                || source.mOutputs[0].field_77994_a <= 0 || source.mFluidInputs.length != 0
                || source.mFluidOutputs.length != 0 || source.mNeedsEmptyOutput
                || source instanceof GTRecipe.GTRecipe_WithAlt) return false;

        // GT 内置掩模已列入原料。若扩展配方仅在元数据中声明掩模，则按声明数量补一次。
        ItemStack[] inputs = GTUtility.copyItemArray(source.mInputs);
        ItemStack mask = null;
        boolean consumed = false;
        for (int i = 0; i < inputs.length; i++) {
            ItemStack input = inputs[i];
            if (!GTUtility.isStackValid(input) || source.getInputChance(i) != 10000) return false;
            if (beam.focusItem != null && GTUtility.areStacksEqual(input, beam.focusItem, !source.isNBTSensitive)) {
                mask = input;
            } else if (input.field_77994_a > 0) consumed = true;
        }
        if (!consumed || source.mSpecialItems != null) return false;
        if (beam.focusItem != null && mask == null) {
            if (!GTUtility.isStackValid(beam.focusItem)) return false;
            mask = beam.focusItem.func_77946_l();
            inputs = Arrays.copyOf(inputs, inputs.length + 1);
            inputs[inputs.length - 1] = mask;
        }
        if (inputs.length > 2) return false;

        // 重新创建元数据，避免 GTRecipe.copy() 丢失元数据，也不回写原靶室的能量和聚焦条件。
        TargetChamberMetadata batch = TargetChamberMetadata.builder(mask == null ? null : mask.func_77946_l())
            .particleID(beam.particleID).amount(beam.amount).build();
        GTRecipeBuilder builder = GTRecipeBuilder.builder().itemInputsUnified(inputs)
            .itemOutputs(GTUtility.copyItemArray(source.mOutputs)).outputChances(source.getOutputChance(0))
            .metadata(TARGET_CHAMBER_METADATA, batch)
            .specialValue(source.mSpecialValue).duration(source.mDuration).eut(source.mEUt);
        if (source.isNBTSensitive) builder.nbtSensitive();
        return !builder.addTo(EXPOSURE).isEmpty();
    }

    private static boolean registered(Fluid fluid) {
        return fluid != null && FluidRegistry.getFluid(fluid.getName()) == fluid;
    }

    private static void liquid(Set<Fluid> seen, Materials material, FluidStack input, long heat) {
        if (input == null || !registered(input.getFluid()) || input.getFluid() == material.mPlasma
                || !seen.add(input.getFluid())) return;
        ionize(GTRecipeBuilder.builder().fluidInputs(input), material.getPlasma(input.amount), heat);
    }

    private static void ionize(GTRecipeBuilder builder, FluidStack output, long heat) {
        // 以实际等离子体涡轮读取的 EU/L 为准，为高效率转子保留余量。主控提速须等比例提高功率。
        long energy = heat * output.amount;
        long ticks = (energy + TierEU.RECIPE_ZPM - 1) / TierEU.RECIPE_ZPM;
        if (ticks <= 0 || ticks > Integer.MAX_VALUE) return;
        builder.fluidOutputs(output).eut(TierEU.RECIPE_ZPM).duration((int) ticks).addTo(PLASMA);
    }
}
