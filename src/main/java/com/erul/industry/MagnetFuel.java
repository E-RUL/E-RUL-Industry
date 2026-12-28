package com.erul.industry;

import static com.erul.industry.EdenRecipes.recipe;
import static com.erul.industry.MagnetBlocks.part;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;
import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.objects.ItemData;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.fluids.GTPPFluids;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

final class MagnetFuel {
    static final RecipeMap<?> MAP = RecipeMapBuilder.of("erulindustry.recipe.magnet")
        .maxIO(2, 0, 2, 0).minInputs(0, 1).build();
    static final int[] FLOW = {0, 39, 92, 95, 885, 399, 2077};
    static final int[] HEAT = {450000, 1800000, 18000000};
    private static final Map<Fluid, Supplement> supplements = new LinkedHashMap<>();
    private static final class Supplement {
        final int grade, value;
        Supplement(int grade, int value) { this.grade = grade; this.value = value; }
    }
    static int bonus(Fluid fluid, int grade, int tier) {
        Supplement s = supplements.get(fluid);
        return s != null && s.grade <= grade && (s.grade < 2 || tier == 6) ? s.value : 0;
    }
    private static void support(FluidStack fluid, int grade, int value) {
        supplements.put(fluid.getFluid(), new Supplement(grade, value));
    }
    static int grade(FluidStack f) {
        for (int i = 0; i < HEAT.length; i++) if (f.getFluid() == Industry.WILDFIRE[i + 3]) return i;
        return -1;
    }
    static FluidStack plasma(int grade, int amount) { return new FluidStack(Industry.WILDFIRE[3 + grade], amount); }

    // Only untagged, single-material commodity shapes. Value is integral per ninth of an ingot.
    static int ninths(ItemData data) {
        if (data == null || data.mMaterial == null || data.mMaterial.mMaterial == null) return 0;
        if (data.mPrefix != OrePrefixes.ingot && data.mPrefix != OrePrefixes.nugget && data.mPrefix != OrePrefixes.block) return 0;
        long amount = data.mMaterial.mAmount;
        if (amount <= 0 || amount > GTValues.M * 9 || amount % (GTValues.M / 9) != 0) return 0;
        return (int)(amount / (GTValues.M / 9));
    }
    static int price(Materials material) {
        if (material == Infinity) return 400000;
        if (material == CosmicNeutronium) return 240000;
        if (material == Neutronium) return 120000;
        if (material == Iron || material == Copper || material == Gold || material == Aluminium) return 100;
        int quality = Math.max(0, material.mToolQuality);
        int temperature = Math.max(0, material.mBlastFurnaceTemp);
        return Math.min(90000, 100 + 300 * quality * quality + 4 * temperature);
    }
    static ItemData commodity(ItemStack stack) {
        if (stack == null || stack.field_77994_a <= 0 || stack.func_77942_o() || stack.func_77984_f()) return null;
        ItemData data = GTOreDictUnificator.getAssociation(stack);
        if (ninths(data) == 0 || data.mMaterial.mMaterial == Materials._NULL) return null;
        return data;
    }
    private static void assemble(ItemStack output, long power, ItemStack... items) {
        recipe(items).fluidInputs(SolderingAlloy.getMolten(576)).itemOutputs(output)
            .duration(600).eut(power).addTo(assemblerRecipes);
    }
    static void register() {
        assemble(part(0, 32), RECIPE_IV, TungstenSteel.getPlates(8), Titanium.getPlates(4));
        assemble(part(1, 32), RECIPE_IV, Titanium.getPlates(8), Silver.getPlates(4));
        assemble(part(2, 16), RECIPE_LuV, part(0, 4), Emitter_IV.get(1), TungstenCarbide.getPlates(4));
        assemble(MagnetGenerator.controller, RECIPE_LuV, Hull_LuV.get(1), Emitter_LuV.get(2),
            Field_Generator_LuV.get(1), Electric_Motor_LuV.get(2), part(2, 4));
        ItemList[] fields = {Field_Generator_LuV, Field_Generator_ZPM, Field_Generator_UV,
            Field_Generator_UEV, Field_Generator_UIV, Field_Generator_UXV};
        long[] voltages = {RECIPE_LuV, RECIPE_ZPM, RECIPE_UV, RECIPE_UEV, RECIPE_UIV, RECIPE_UXV};
        for (int i = 0; i < fields.length; i++) {
            if (i % 2 == 0) assemble(part(3 + i / 2, 64), voltages[i], part(1, 16), fields[i].get(1),
                i == 0 ? TungstenSteel.getPlates(16) : part(2 + i / 2, 32));
            assemble(part(6 + i, 1), voltages[i], fields[i].get(2), part(3 + i / 2, 4),
                i == 0 ? part(2, 8) : part(5 + i, 1));
        }
        support(Hydrogen.getGas(1), 0, 120);
        support(Methane.getGas(1), 0, 180);
        support(Ethanol.getFluid(1), 0, 240);
        support(new FluidStack(GTPPFluids.Kerosene, 1), 0, 600);
        support(Diesel.getFluid(1), 0, 720);
        support(NitroFuel.getFluid(1), 0, 1000);
        support(new FluidStack(GTPPFluids.RP1, 1), 1, 2400);
        support(new FluidStack(GTPPFluids.H8N4C2O4RocketFuel, 1), 1, 15000);
        support(Water.getFluid(1), 2, 1);
        support(Iron.getMolten(1), 2, 6);
        support(Neutronium.getMolten(1), 2, 7500);
        for (int i = 0; i < HEAT.length; i++) {
            String info = "核心 " + (2 * i + 1) + " 级起 · " + HEAT[i] + " EU/L";
            recipe().fluidInputs(plasma(i, 1)).duration(20).eut(0).setNEIDesc(info, "按供料和动力仓负载调节").fake().addTo(MAP);
            for (Map.Entry<Fluid, Supplement> entry : supplements.entrySet()) {
                Supplement s = entry.getValue();
                if (s.grade > i) continue;
                recipe(GTUtility.getIntegratedCircuit(20)).fluidInputs(plasma(i, 1), new FluidStack(entry.getKey(), 100))
                    .duration(20).eut(0).setNEIDesc(info, "主控电路 20 · 每升辅料增加 " + s.value + " EU",
                        s.grade == 2 ? "非燃料需核心 VI" : "每升等离子体最多同化 100 L").fake().addTo(MAP);
            }
        }
        for (Materials m : new Materials[]{Iron, Neutronium, CosmicNeutronium, Infinity}) {
            recipe(GTUtility.getIntegratedCircuit(21), m.getIngots(1)).fluidInputs(plasma(2, 1)).duration(20).eut(0)
                .setNEIDesc("核心 VI · 主控电路 21", "总线投入锭、粒或块，每锭增加 " + 9 * price(m) + " EU",
                    "每升最多同化一锭，按材料含量折算").fake().addTo(MAP);
        }
    }
}
