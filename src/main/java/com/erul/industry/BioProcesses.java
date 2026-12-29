package com.erul.industry;

import static gregtech.api.util.GTRecipeConstants.GLASS;
import static gregtech.api.util.GTRecipeConstants.SIEVERT;

import bartworks.API.enums.BioCultureEnum;
import bartworks.API.enums.BioDataEnum;
import bartworks.API.recipe.BartWorksRecipeMaps;
import bartworks.common.items.ItemLabModule;
import bartworks.common.loaders.BioItemList;
import bartworks.common.tileentities.tiered.MTERadioHatch;
import bartworks.util.BioCulture;
import bartworks.util.BioData;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.recipe.Sievert;
import gregtech.common.items.MetaGeneratedItem98.FluidCell;
import gregtech.common.items.behaviors.BehaviourDataOrb;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

/** BW's module operations are dynamic, even though the native table includes NEI demonstration rows. */
final class BioProcesses {
    static boolean lab(RecipeMap<?> map) { return map == BartWorksRecipeMaps.bioLabRecipes; }
    static boolean vat(RecipeMap<?> map) { return map == BartWorksRecipeMaps.bacterialVatRecipes; }
    static boolean selector(ItemStack stack) {
        return stack != null && (stack.func_77973_b() instanceof ItemLabModule || culture(stack) != null);
    }

    private static int module(ItemStack stack) {
        if (stack == null || stack.field_77994_a <= 0 || !(stack.func_77973_b() instanceof ItemLabModule)) return -1;
        int meta = stack.func_77960_j();
        return meta >= 0 && meta < 5 ? meta : -1;
    }

    static Stream<GTRecipe> laboratory(ItemStack[] input, ItemStack installed, boolean pattern) {
        int selected = module(installed);
        List<GTRecipe> rows = new ArrayList<>();
        for (ItemStack sample : input) {
            if (sample == null || sample.field_77994_a <= 0 || sample.func_77978_p() == null) continue;
            int first = pattern ? 0 : selected;
            int last = pattern ? 4 : selected;
            for (int mode = first; mode >= 0 && mode <= last; mode++) {
                if (mode == 3) {
                    if (culture(sample) == null) continue;
                    for (ItemStack gene : input) {
                        if (gene != null && gene.field_77994_a > 0 && gene.func_77978_p() != null) {
                            add(rows, build(mode, sample, gene));
                        }
                    }
                } else add(rows, build(mode, sample, null));
            }
        }
        return rows.stream();
    }

    static Stream<GTRecipe> patternRows(ItemStack[] inputs, ItemStack[] outputs) {
        List<GTRecipe> rows = new ArrayList<>();
        // A plasmid or cloned culture names the template. The data orbs stay in the machine.
        for (ItemStack output : outputs) {
            if (output == null || output.func_77978_p() == null) continue;
            if (GTUtility.areStacksEqual(output, ItemList.EmptyPlasmid.get(1), true)) {
                BioData gene = lookup(output.func_77978_p().func_74779_i("Name"));
                if (gene != null) add(rows, build(2, orb(gene), null));
            } else {
                BioCulture dish = culture(output);
                if (dish != null && dish.getdDNA() != null) add(rows, build(4, orb(dish.getdDNA()), null));
            }
        }
        return Stream.concat(laboratory(inputs, null, true), rows.stream());
    }

    static boolean needsPhysicalTemplate(GTRecipe recipe, ItemStack raw) {
        return recipe instanceof LabRow && raw.field_77994_a == 0 && orb(raw) != null;
    }

    private static void add(List<GTRecipe> rows, GTRecipe row) {
        if (row != null) rows.add(row);
    }

    private static BioCulture culture(ItemStack item) {
        if (item == null || item.func_77978_p() == null || !GTUtility.areStacksEqual(
                item, BioCultureEnum.NullBioCulture.culture.get(1), true)) return null;
        String name = item.func_77978_p().func_74779_i("Name");
        BioCultureEnum registered = BioCultureEnum.LOOKUPS_BY_NAME.get(name);
        return registered == null || registered == BioCultureEnum.NullBioCulture
            ? null : BioCulture.getBioCultureFromNBTTag(item.func_77978_p());
    }
    private static BioData lookup(String name) {
        BioDataEnum actual = BioDataEnum.LOOKUPS_BY_NAME.get(name);
        return actual == null || actual == BioDataEnum.NullBioData ? null : actual.getBioData();
    }
    private static BioData orb(ItemStack stack) {
        return GTUtility.areStacksEqual(stack, ItemList.Tool_DataOrb.get(1), true)
            && "DNA Sample".equals(BehaviourDataOrb.getDataTitle(stack))
            ? lookup(BehaviourDataOrb.getDataName(stack)) : null;
    }
    private static ItemStack orb(BioData type) {
        ItemStack stack = ItemList.Tool_DataOrb.get(1);
        BehaviourDataOrb.setDataTitle(stack, "DNA Sample");
        BehaviourDataOrb.setDataName(stack, type.getName());
        return stack;
    }
    private static ItemStack copy(ItemStack sample, int n) {
        ItemStack stack = sample.func_77946_l();
        stack.field_77994_a = n;
        return stack;
    }
    private static ItemStack transformed(BioCulture culture, BioData gene) {
        // BW resolves the DNA pair to a registered culture, including its fluid and dish identity.
        BioCulture result = culture.setPlasmid(gene);
        BioCultureEnum registered = BioCultureEnum.LOOKUPS_BY_BIODATA.get(result);
        return registered == null || registered == BioCultureEnum.NullBioCulture
            ? null : BioCultureEnum.getPetriDish(result);
    }

    private static GTRecipe build(int module, ItemStack sample, ItemStack gene) {
        BioData code;
        ItemStack[] ingredients;
        ItemStack product;
        int baseTier = 0, cells = 1;
        FluidStack liquid = module == 0 || module == 3 ? GTModHandler.getDistilledWater(1000)
            : GTModHandler.getLiquidDNA(module == 4 ? 8000 : 1000);
        if (liquid == null) return null;
        switch (module) {
            case 0: {
                BioCulture dish = culture(sample);
                if (dish == null) return null;
                BioCulture registered = BioCulture.getBioCulture(dish.getName());
                code = registered == null ? null : registered.getdDNA();
                if (code == null) return null;
                product = BioDataEnum.getDNASampleFlask(code);
                ingredients = new ItemStack[]{copy(sample,1), ItemList.EmptyDNAFlask.get(1),
                    ItemList.DetergentPowder.get(1), Materials.Ethanol.getCells(1)};
                break;
            }
            case 1:
                if (!GTUtility.areStacksEqual(sample, ItemList.EmptyDNAFlask.get(1), true)) return null;
                code = lookup(sample.func_77978_p().func_74779_i("Name"));
                if (code == null) return null;
                product = orb(code);
                baseTier = 1;
                cells = 2;
                ingredients = new ItemStack[]{copy(sample,1), ItemList.Tool_DataOrb.get(1),
                    FluidCell.FLUORESCENT_DNA.get(), FluidCell.POLYMERASE.get()};
                break;
            case 2:
                code = orb(sample);
                if (code == null) return null;
                product = BioDataEnum.getPlasmidCell(code);
                baseTier = 1;
                ingredients = new ItemStack[]{copy(sample,0), copy(orb(BioDataEnum.BetaLactamase.getBioData()),0),
                    FluidCell.ENZYME_SOLUTION.get(), ItemList.EmptyPlasmid.get(1)};
                break;
            case 3: {
                BioCulture dish = culture(sample);
                if (dish == null || !GTUtility.areStacksEqual(gene, ItemList.EmptyPlasmid.get(1), true)) return null;
                code = lookup(gene.func_77978_p().func_74779_i("Name"));
                if (code == null) return null;
                product = transformed(dish, code);
                baseTier = 1;
                ingredients = new ItemStack[]{copy(sample,1), copy(gene,1), FluidCell.PENICILLIN.get()};
                break;
            }
            case 4: {
                code = orb(sample);
                BioCulture dish = code == null ? null : BioCulture.getBioCulture(code);
                if (dish == null) return null;
                product = transformed(dish, code);
                baseTier = 3;
                cells = 0;
                ingredients = new ItemStack[]{copy(sample,0), ItemList.EmptyPetriDish.get(1),
                    ItemList.PlasmaMembrane.get(1), ItemList.Circuit_Chip_Stemcell.get(1)};
                break;
            }
            default: return null;
        }
        int tier = code.getTier() + baseTier;
        int chance = Math.min(10000, code.getChance());
        if (product == null || chance <= 0 || tier < 0 || tier >= GTValues.V.length) return null;
        ItemStack[] outputs = cells > 0 ? new ItemStack[]{product, ItemList.Cell_Empty.get(cells)}
            : new ItemStack[]{product};
        return new LabRow(ingredients, outputs, BioItemList.mBioLabParts[module],
            cells > 0 ? new int[]{chance,10000} : new int[]{chance}, liquid, GTUtility.safeInt(GTValues.V[tier]));
    }

    private static final class LabRow extends GTRecipe {
        LabRow(ItemStack[] inputs, ItemStack[] outputs, ItemStack module, int[] chances, FluidStack liquid, int eut) {
            super(false, null, outputs, module, null, chances, null, null, new FluidStack[]{liquid}, null, 500, eut, 0);
            mInputs = inputs;
            isNBTSensitive = true;
            setRecipeCategory(BartWorksRecipeMaps.bioLabRecipes.getDefaultRecipeCategory());
        }

        @Override protected RecipeItemInput[] buildItemInputCache() {
            RecipeItemInput[] costs = new RecipeItemInput[mInputs.length];
            for (int i = 0; i < costs.length; i++)
                costs[i] = new RecipeItemInput(Integer.MAX_VALUE - i, mInputs[i], mInputs[i].field_77994_a, true,
                    new ItemStack[]{mInputs[i]});
            return costs;
        }
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a != null && b != null && a.func_77969_a(b) && ItemStack.func_77970_a(a,b);
    }

    private static boolean hasSample(MegaIndustry machine, ItemStack sample, int slots) {
        for (MTEHatchInputBus bus : machine.mInputBusses) if (bus.isValid()) {
            for (int i = 0; i < bus.func_70302_i_(); i++) {
                ItemStack actual = bus.func_70301_a(i);
                if (actual != null && actual.field_77994_a > 0 && same(sample, actual) && --slots == 0) return true;
            }
        }
        return false;
    }

    static FactoryCharge prepare(MegaIndustry machine, RecipeMap<?> map, GTRecipe recipe) {
        Condition condition = condition(map, recipe);
        if (condition != null) {
            String problem = condition.problem(machine);
            if (problem != null) return FactoryCharge.blocked(problem);
        }
        if (recipe instanceof LabRow) for (int i = 0; i < recipe.mInputs.length; i++) {
            ItemStack sample = recipe.mInputs[i];
            if (sample.field_77994_a != 0) continue;
            int slots = 1;
            for (int j = 0; j < i; j++) if (same(recipe.mInputs[j], sample)) slots++;
            if (!hasSample(machine, sample, slots))
                return FactoryCharge.blocked("普通输入总线需 " + slots + " 槽 DNA 数据球 · " + sample.func_82833_r());
        }
        return FactoryCharge.NONE;
    }

    static Condition condition(RecipeMap<?> map, GTRecipe row) {
        if (vat(map)) {
            Sievert dose = row.getMetadataOrDefault(SIEVERT, new Sievert(0, false));
            return new Condition(row.mSpecialItems instanceof ItemStack ? (ItemStack) row.mSpecialItems : null,
                row.getMetadataOrDefault(GLASS, 0), dose.sievert, dose.isExact, true);
        }
        return row instanceof LabRow ? new Condition((ItemStack) row.mSpecialItems, 0, 0, false, false) : null;
    }

    static final class Condition {
        final ItemStack selector;
        final int glass, dose;
        final boolean exact, vat;
        Condition(ItemStack selector, int glass, int dose, boolean exact, boolean vat) {
            this.selector = selector == null ? null : copy(selector,1);
            this.glass = glass;
            this.dose = dose;
            this.exact = exact;
            this.vat = vat;
        }
        String problem(MegaIndustry machine) {
            ItemStack installed = machine.getControllerSlot();
            if (selector != null && !same(selector, installed)) return "主控槽需 " + selector.func_82833_r();
            if (!vat) return null;
            if (machine.bioGlass < glass) return "六罐观察窗需硼玻璃 " + GTValues.VN[Math.min(glass, GTValues.VN.length-1)];
            boolean installedDose = false;
            for (MTEHatch hatch : machine.auxiliaries) if (hatch instanceof MTERadioHatch && hatch.isValid()
                    && VoidEndpoint.installed(hatch.getBaseMetaTileEntity())) {
                installedDose = true;
                int actual = ((MTERadioHatch) hatch).getSievert();
                if (exact ? actual == dose : actual >= dose) return null;
            }
            if (!installedDose && dose == 0) return null;
            return "辐射仓需 " + (exact ? "恰好 " : "至少 ") + dose + " Sv";
        }
        NBTTagCompound save() {
            NBTTagCompound nbt = new NBTTagCompound();
            if (selector != null) nbt.func_74782_a("selector", selector.func_77955_b(new NBTTagCompound()));
            nbt.func_74768_a("glass",glass);
            nbt.func_74768_a("dose",dose);
            nbt.func_74757_a("exact",exact);
            nbt.func_74757_a("vat",vat);
            return nbt;
        }
        static Condition read(NBTTagCompound nbt) {
            return new Condition(ItemStack.func_77949_a(nbt.func_74775_l("selector")), nbt.func_74762_e("glass"),
                nbt.func_74762_e("dose"), nbt.func_74767_n("exact"), nbt.func_74767_n("vat"));
        }
    }
}
