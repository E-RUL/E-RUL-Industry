package com.erul.industry;

import static com.erul.industry.EdenRecipes.recipe;
import static com.erul.industry.IndustryAssembly.*;
import static com.erul.industry.MagnetBlocks.part;
import static com.erul.industry.MagnetBlocks.recovery;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;
import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;

import com.dreammaster.item.NHItemList;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.SubTag;
import gregtech.api.objects.ItemData;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.api.util.recipe.Scanning;
import gtPlusPlus.core.fluids.GTPPFluids;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

final class MagnetFuel {
    static final RecipeMap<?> MAP = RecipeMapBuilder.of("erulindustry.recipe.magnet")
        .maxIO(2, 0, 2, 0).minInputs(0, 1).build();
    private static final int[] FLOW = {0, 32, 256, 256, 6827, 6827, 32768};
    private static final int[] FULL_FLOW = {0, 32, 256, 256, 640, 1280, 32768};
    static final int[] HEAT = {5242880, 10485760, 1342177280};
    static final int PLASMA_PER_INGOT = 512;
    private static final Map<Fluid, Supplement> supplements = new LinkedHashMap<>();

    static int[] flowRates(int grade) {
        return grade == 2 ? FULL_FLOW : FLOW;
    }

    static final class Supplement {
        final int grade, value, plasmaLitres, inputLitres;

        Supplement(int grade, int value, int plasmaLitres, int inputLitres) {
            this.grade = grade;
            this.value = value;
            this.plasmaLitres = plasmaLitres;
            this.inputLitres = inputLitres;
        }

        int limit(int litres, long heat, long budget) {
            // Cap before scaling, even when the dynamo can accept Long.MAX_VALUE EU.
            long available = Math.min(budget, litres * heat);
            long volume = (long) litres * inputLitres / plasmaLitres;
            // energy() rounds down to integer EU. Allow a payment that fits the budget exactly.
            long affordable = ((available + 1) * 100 * inputLitres - 1) / (heat * plasmaLitres * value);
            return (int) Math.min(volume, affordable);
        }

        long energy(int paid, long heat) {
            return paid * heat * plasmaLitres * value / (100L * inputLitres);
        }
    }
    static Supplement supplement(Fluid fluid, int grade, int tier) {
        Supplement s = supplements.get(fluid);
        return s != null && s.grade <= grade && (s.grade < 2 || tier == 6) ? s : null;
    }
    private static void support(FluidStack fluid, int grade, int value) {
        supplements.put(fluid.getFluid(), new Supplement(grade, value, 1, 100));
    }
    private static void supportMetal(Materials material) {
        supplements.put(material.getMolten(1).getFluid(),
            new Supplement(2, price(material), PLASMA_PER_INGOT, (int) GTValues.L));
    }
    static int grade(FluidStack f) {
        for (int i = 0; i < HEAT.length; i++) if (f.getFluid() == Industry.WILDFIRE[i + 3]) return i;
        return -1;
    }
    static FluidStack plasma(int grade, int amount) { return new FluidStack(Industry.WILDFIRE[3 + grade], amount); }

    // Only untagged, single-material commodity shapes. Nine equal units per ingot, before the final percentage conversion.
    static int ninths(ItemData data) {
        if (data == null || data.mMaterial == null || data.mMaterial.mMaterial == null) return 0;
        if (data.mPrefix != OrePrefixes.ingot && data.mPrefix != OrePrefixes.nugget && data.mPrefix != OrePrefixes.block) return 0;
        long amount = data.mMaterial.mAmount;
        if (amount <= 0 || amount > GTValues.M * 9 || amount % (GTValues.M / 9) != 0) return 0;
        return (int)(amount / (GTValues.M / 9));
    }
    static int price(Materials material) {
        if (material == Infinity) return 200;
        if (material == CosmicNeutronium) return 100;
        if (material == Neutronium) return 80;
        if (material == Naquadah || material == NaquadahAlloy || material == NaquadahEnriched || material == Naquadria) return 50;
        if (material == Uranium || material == Uranium235 || material == Thorium || material == Plutonium
                || material == Plutonium241 || material == Americium) return 32;
        if (material == Iron || material == Copper || material == Gold || material == Aluminium) return 6;
        if (material.mBlastFurnaceTemp >= 3000 || material.mToolQuality >= 5) return 20;
        return material.mBlastFurnaceTemp > 0 || material.mToolQuality >= 2 ? 9 : 2;
    }
    static ItemData commodity(ItemStack stack) {
        if (stack == null || stack.field_77994_a <= 0 || stack.func_77942_o() || stack.func_77984_f()) return null;
        ItemData data = GTOreDictUnificator.getAssociation(stack);
        if (ninths(data) == 0 || !data.mMaterial.mMaterial.contains(SubTag.METAL)) return null;
        return data;
    }
    private static void assemble(ItemStack output, long power, FluidStack liquid, ItemStack... items) {
        NeuralCircuits.validate(items, new FluidStack[]{liquid}, false);
        if (items.length > 6 || recipe(items).fluidInputs(liquid).itemOutputs(output)
            .duration(600).eut(power).addTo(assemblerRecipes).isEmpty()) {
            throw new IllegalStateException("Failed magnet assembly for " + output);
        }
    }
    private static void equipment() {
        assemble(part(0, 32), RECIPE_IV, Polytetrafluoroethylene.getMolten(1152),
            TungstenSteel.getPlates(16), Titanium.getPlates(8), GTOreDictUnificator.get("frameGtTungstenSteel", 4),
            GTOreDictUnificator.get("screwTungstenSteel", 32), GTOreDictUnificator.get("foilGold", 16));
        assemble(part(1, 32), RECIPE_IV, Silver.getMolten(576), Titanium.getPlates(16), Silver.getPlates(8),
            GTOreDictUnificator.get("foilPolytetrafluoroethylene", 32), GTOreDictUnificator.get("wireFineGold", 32),
            GTOreDictUnificator.get("screwTungstenSteel", 16));
        assemble(part(2, 16), RECIPE_LuV, SolderingAlloy.getMolten(576), part(0, 4), Emitter_IV.get(1),
            TungstenCarbide.getPlates(4), Circuit_Chip_HPIC.get(8), GTOreDictUnificator.get("wireFineElectrumFlux", 32),
            GTOreDictUnificator.get("ringOsmiridium", 4));
        // A LuV generator must be researchable before the UV TecTech research station.
        scannedLine(MagnetGenerator.controller.func_77946_l(), part(2, 1), RECIPE_LuV, 900, new Scanning(1200, RECIPE_IV),
            new FluidStack[]{SolderingAlloy.getMolten(1728), Lubricant.getFluid(2000),
                LiquidNitrogen.getFluid(2000), new FluidStack(Industry.WILDFIRE[2], 1000)},
            Hull_LuV.get(1), Emitter_LuV.get(2), Field_Generator_LuV.get(2), Electric_Motor_LuV.get(4),
            Electric_Pump_LuV.get(2), Sensor_LuV.get(2), NHItemList.CircuitLuV.get(4), Circuit_Chip_HPIC.get(8),
            metal("wireGt01SuperconductorLuV", 8), TungstenCarbide.getPlates(8), metal("ringOsmiridium", 8),
            part(2, 4), Industry.Part.WILDFIRE_EGG.stack());

        assemble(part(3, 32), RECIPE_LuV, Polybenzimidazole.getMolten(1152), part(1, 16), Field_Generator_LuV.get(1),
            TungstenSteel.getPlates(16), Industry.Part.WILDFIRE_EGG.stack(), metal("wireGt16NiobiumTitanium", 16),
            metal("foilPolytetrafluoroethylene", 32));
        assemble(part(4, 32), RECIPE_UV, Polybenzimidazole.getMolten(1152), part(1, 16), Field_Generator_UV.get(1),
            part(3, 32), SubspaceMetals.hes.get(OrePrefixes.ingot, 8), metal("wireGt01SuperconductorUV", 16),
            metal("foilPolytetrafluoroethylene", 32));
        assemble(part(5, 32), RECIPE_UIV, Polybenzimidazole.getMolten(1152), part(1, 16), Field_Generator_UIV.get(1),
            part(4, 32), SubspaceMetals.aus.get(OrePrefixes.ingot, 16), metal("wireGt01SuperconductorUIV", 16),
            metal("foilPolytetrafluoroethylene", 32));

        assemble(part(6, 1), RECIPE_LuV, SolderingAlloy.getMolten(1152), Field_Generator_LuV.get(4), part(3, 8),
            part(2, 8), Industry.Part.WILDFIRE_EGG.stack(), Sensor_LuV.get(2), TungstenCarbide.getPlates(8));
        assemble(part(7, 1), RECIPE_ZPM, SolderingAlloy.getMolten(1152), Field_Generator_ZPM.get(4), part(3, 8),
            part(6, 1), Industry.Part.WILDFIRE_EGG.stack(), Sensor_ZPM.get(2), NaquadahAlloy.getPlates(8));
        assemble(part(8, 1), RECIPE_UV, SolderingAlloy.getMolten(1152), Field_Generator_UV.get(4), part(4, 8),
            part(7, 1), SubspaceMetals.hes.get(OrePrefixes.ingot, 8), Sensor_UV.get(2), DeepSpace.part(1, OrePrefixes.plate, 8));
        line(part(9, 1), part(8, 1), RECIPE_UEV, 600, 64, 300,
            new FluidStack[]{solder(1152), SuperCoolant.getFluid(4000), Polybenzimidazole.getMolten(1152)},
            part(8, 1), part(4, 8), Field_Generator_UEV.get(4), Sensor_UEV.get(2), Emitter_UEV.get(2),
            NHItemList.CircuitUEV.get(4), Circuit_Chip_UHPIC.get(16), metal("wireGt01SuperconductorUEV", 16),
            metal("ringInfinity", 8), metal("plateTritanium", 8), SubspaceMetals.aus.get(OrePrefixes.ingot, 12),
            DeepSpace.part(2, OrePrefixes.plate, 8));
        line(part(10, 1), part(9, 1), RECIPE_UIV, 800, 128, 480,
            new FluidStack[]{solder(2304), SuperCoolant.getFluid(8000), DimensionallyShiftedSuperfluid.getFluid(1000)},
            part(9, 1), part(5, 8), Field_Generator_UIV.get(4), Sensor_UIV.get(4), Emitter_UIV.get(2),
            NHItemList.CircuitUIV.get(4), Circuit_Chip_Optical.get(16), metal("wireGt01SuperconductorUIV", 16),
            metal("ringTranscendentMetal", 8), metal("plateCosmicNeutronium", 8), SubspaceMetals.aus.get(OrePrefixes.ingot, 16),
            DeepSpace.part(3, OrePrefixes.plate, 8));
        line(part(11, 1), part(10, 1), RECIPE_UXV, 1200, 256, 900,
            new FluidStack[]{solder(4608), SuperCoolant.getFluid(16000), DimensionallyShiftedSuperfluid.getFluid(4000),
                SpaceTime.getMolten(1152)},
            part(10, 1), part(5, 8), Field_Generator_UXV.get(4), Sensor_UXV.get(4), Emitter_UXV.get(4),
            NHItemList.CircuitUXV.get(4), Circuit_Chip_Optical.get(32), metal("wireGt01SuperconductorUMV", 16),
            metal("wireFineHypogen", 32), metal("ringTranscendentMetal", 16), metal("plateCosmicNeutronium", 16),
            SubspaceMetals.aus.get(OrePrefixes.ingot, 20), DeepSpace.coupledPlate(3, 8));

        assemble(recovery(0), RECIPE_LuV, SolderingAlloy.getMolten(576), Field_Generator_LuV.get(1), part(1, 8),
            part(2, 2), Industry.Part.WILDFIRE_EGG.stack(), Silver.getPlates(8), Electric_Pump_LuV.get(1));
        assemble(recovery(1), RECIPE_UV, DeepSpace.molten(1, 576), Field_Generator_UV.get(1), part(1, 8),
            part(2, 2), SubspaceMetals.hes.get(OrePrefixes.ingot, 8), recovery(0), Electric_Pump_UV.get(1));
        assemble(recovery(2), RECIPE_UEV, DeepSpace.molten(2, 576), Field_Generator_UEV.get(1), part(1, 8),
            part(2, 2), SubspaceMetals.aus.get(OrePrefixes.ingot, 12), recovery(1), Electric_Pump_UEV.get(1));
        line(recovery(3), recovery(2), RECIPE_UIV, 800, 128, 420,
            new FluidStack[]{solder(1728), DeepSpace.molten(3, 576), SuperCoolant.getFluid(8000),
                DimensionallyShiftedSuperfluid.getFluid(1000)},
            recovery(2), part(1, 8), part(2, 2), Field_Generator_UIV.get(2), Electric_Pump_UIV.get(4),
            Electric_Motor_UIV.get(2), Sensor_UIV.get(2), NHItemList.CircuitUIV.get(4), Circuit_Chip_UHPIC.get(16),
            metal("wireGt01SuperconductorUIV", 16), metal("plateTranscendentMetal", 8), metal("ringInfinity", 8),
            SubspaceMetals.aus.get(OrePrefixes.ingot, 16));
        line(recovery(4), recovery(3), RECIPE_UXV, 1000, 256, 720,
            new FluidStack[]{solder(3456), DeepSpace.molten(3, 576), SuperCoolant.getFluid(16000),
                DimensionallyShiftedSuperfluid.getFluid(4000)},
            recovery(3), part(1, 8), part(2, 2), Field_Generator_UXV.get(2), Electric_Pump_UXV.get(4),
            Electric_Motor_UXV.get(2), Sensor_UXV.get(4), NHItemList.CircuitUXV.get(4), Circuit_Chip_UHPIC.get(32),
            metal("wireGt01SuperconductorUMV", 16), metal("wireFineHypogen", 32), metal("plateCosmicNeutronium", 8),
            metal("ringTranscendentMetal", 8), DeepSpace.coupledPlate(1, 2));
    }
    static void register() {
        equipment();
        support(Hydrogen.getGas(1), 0, 2);
        support(Methane.getGas(1), 0, 3);
        support(Ethanol.getFluid(1), 0, 4);
        support(new FluidStack(GTPPFluids.Kerosene, 1), 0, 6);
        support(Diesel.getFluid(1), 0, 8);
        support(NitroFuel.getFluid(1), 0, 10);
        support(new FluidStack(GTPPFluids.RP1, 1), 1, 15);
        support(new FluidStack(GTPPFluids.H8N4C2O4RocketFuel, 1), 1, 20);
        support(Water.getFluid(1), 2, 1);
        supportMetal(Iron);
        supportMetal(Neutronium);
        for (int i = 0; i < HEAT.length; i++) {
            String info = "线圈 " + (i + 1) + " 级起 · 顶配 " + HEAT[i] + " EU/L";
            int[] flow = flowRates(i);
            recipe().fluidInputs(plasma(i, 1)).duration(20).eut(0)
                .setNEIDesc(info, "核心 I～III · " + flow[1] + " / " + flow[2] + " / " + flow[3] + " L/s",
                    "核心 IV～VI · " + flow[4] + " / " + flow[5] + " / " + flow[6] + " L/s",
                    "按供料和动力仓负载调节").fake().addTo(MAP);
            for (Map.Entry<Fluid, Supplement> entry : supplements.entrySet()) {
                Supplement s = entry.getValue();
                if (s.grade > i) continue;
                String ratio = "每 " + s.plasmaLitres + " L 等离子体最多同化 " + s.inputLitres + " L";
                recipe(GTUtility.getIntegratedCircuit(20))
                    .fluidInputs(plasma(i, s.plasmaLitres), new FluidStack(entry.getKey(), s.inputLitres))
                    .duration(20).eut(0).setNEIDesc(s.grade == 2 ? "核心 VI · 线圈 III" : info,
                        "主控电路 20 · 满额 +" + s.value + "%", ratio, "按实投量增发").fake().addTo(MAP);
            }
        }
        for (Materials m : new Materials[]{Iron, Uranium, Naquadah, Neutronium, CosmicNeutronium, Infinity}) {
            recipe(GTUtility.getIntegratedCircuit(21), m.getIngots(1)).fluidInputs(plasma(2, PLASMA_PER_INGOT))
                .duration(20).eut(0).setNEIDesc("核心 VI · 主控电路 21", "普通或 ME 输入总线 · 满额 +" + price(m) + "%",
                    "每 " + PLASMA_PER_INGOT + " L 最多同化一锭", "金属粒、锭、块按材料含量折算").fake().addTo(MAP);
        }
    }
}
