/*
 * Adapted from TenkeiTech 1.1.7 for E-RUL Halo.
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.erul.industry.halo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.github.vfyjxf.nee.config.NEEConfig;
import com.github.vfyjxf.nee.processor.GregTech5RecipeProcessor;
import com.github.vfyjxf.nee.processor.IRecipeProcessor;
import com.github.vfyjxf.nee.processor.RecipeProcessor;
import com.github.vfyjxf.nee.utils.ItemUtils;

import codechicken.nei.PositionedStack;
import codechicken.nei.item.ItemFluidDisplay;
import codechicken.nei.recipe.IRecipeHandler;
import com.erul.industry.AssemblyCondensate;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.IDamagableItem;
import gregtech.api.recipe.RecipeCategory;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTUtility;
import gregtech.nei.GTNEIDefaultHandler.FixedPositionedStack;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIsaMill;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;
import tectech.recipe.TecTechRecipeMaps;

public final class HaloRecipes extends GregTech5RecipeProcessor {
    private HaloRecipes() { super(true); }

    /** Attach metadata to the processing packet only, never to the positive ingredients. */
    public static void describe(NBTTagCompound input, Object handler) {
        if (!(handler instanceof gregtech.nei.GTNEIDefaultHandler) || input == null) return;
        Minecraft mc = Minecraft.func_71410_x();
        Halo.Session session = mc.field_71439_g == null ? null : Halo.session(mc.field_71439_g);
        if (session == null) return;
        gregtech.api.recipe.RecipeMap<?> map = ((gregtech.nei.GTNEIDefaultHandler)handler).getRecipeMap();
        if (map != null) input.func_74778_a(HaloPatternHint.KEY, map.unlocalizedName);
    }

    static void install() {
        List<IRecipeProcessor> processors = RecipeProcessor.recipeProcessors;
        for (int i = 0; i < processors.size(); i++) {
            IRecipeProcessor processor = processors.get(i);
            if (processor instanceof HaloRecipes) return;
            if (processor instanceof GregTech5RecipeProcessor) {
                processors.add(i, new HaloRecipes());
                return;
            }
        }
        org.apache.logging.log4j.LogManager.getLogger("erulindustry").warn("全息环未找到 NEI 的 GT 样板处理器");
    }

    static Item markerItem() {
        // TT and Jingwei read the same item from the processing pattern's input list.
        Item tt = GameRegistry.findItem("tenkeitech", "pattern_catalyst_marker");
        return tt != null ? tt : HaloMarker.local;
    }

    @Override
    public List<PositionedStack> getRecipeInput(IRecipeHandler recipe, int recipeIndex, String identifier) {
        Minecraft minecraft = Minecraft.func_71410_x();
        if (minecraft.field_71439_g == null) return Collections.emptyList();
        Halo.Session session = Halo.session(minecraft.field_71439_g);
        if (session == null) return Collections.emptyList();
        Settings settings = session.settings;
        boolean preserveCircuits = settings.on(Ability.CIRCUIT);
        Item marker = settings.on(Ability.CATALYST) ? markerItem() : null;
        boolean recordCatalysts = marker != null;
        RecipeCategory category = RecipeCategory.ALL_RECIPE_CATEGORIES.get(identifier);
        boolean replaceCondensate = settings.on(Ability.FLUID) && category != null
            && category.recipeMap == TecTechRecipeMaps.condensateAssemblingRecipes;
        boolean filterCutterFluids = settings.on(Ability.CUTTER) && category != null && isCutterRecipeMap(category.recipeMap);
        if (!preserveCircuits && !recordCatalysts && !replaceCondensate && !filterCutterFluids)
            // NEE tries the next registered processor when a processor returns no inputs.
            // Calling super here would still consume the recipe ahead of other integrations.
            return Collections.emptyList();

        List<PositionedStack> recipeInputs = new ArrayList<>();
        for (PositionedStack positionedStack : recipe.getIngredientStacks(recipeIndex)) {
            if (positionedStack == null || positionedStack.item == null) continue;
            if (filterCutterFluids && ItemUtils.getFluidFromDisplayStack(positionedStack.item) != null) continue;

            PositionedStack copy = positionedStack.copy();
            if (replaceCondensate) replaceCondensateWithSource(copy);
            boolean recordZero = recordCatalysts && isZeroInput(copy, copy.item);
            if (copy.item.field_77994_a == 0 || recordZero) {
                if (isProgrammedCircuit(copy.item)) {
                    if (!preserveCircuits && !NEEConfig.includeNonConsumableIngredients) continue;
                    preserveProgrammedCircuit(copy, preserveCircuits && recordZero);
                } else if (recordCatalysts && isResearchData(copy.item)) {
                    continue;
                } else if (recordZero && reusable(copy.item, marker)) {
                    replaceWithCatalystMarker(copy, marker);
                } else if (NEEConfig.includeNonConsumableIngredients) {
                    copy.item.field_77994_a = 1;
                } else {
                    continue;
                }
            }
            recipeInputs.add(copy);
        }
        return recipeInputs;
    }

    private static boolean isZeroInput(PositionedStack stack, ItemStack variant) {
        // GT can hide quantities. NEE can also set the displayed zero to one on an earlier transfer.
        if (stack instanceof FixedPositionedStack) {
            FixedPositionedStack fixed = (FixedPositionedStack)stack;
            if (!fixed.mIsInput || fixed.realStackSize != 0) return false;
            if (variant.field_77994_a == 1 && (!fixed.renderRealStackSize || stack.items.length == 1))
                return ItemUtils.getFluidFromDisplayStack(variant) == null;
        }
        return variant.field_77994_a == 0;
    }

    private static boolean reusable(ItemStack stack, Item marker) {
        Item item = stack.func_77973_b();
        if (item == null || item == marker || item instanceof HaloMarker
            || item == GameRegistry.findItem("tenkeitech", "universal_wand")
            || ItemUtils.getFluidFromDisplayStack(stack) != null
            || stack.func_77958_k() > 0 || item instanceof IDamagableItem) return false;
        return !MTEChemicalPlant.isCatalyst(stack) && !MTEIsaMill.isMillingBall(stack);
    }

    private static boolean isCutterRecipeMap(gregtech.api.recipe.RecipeMap<?> recipeMap) {
        return recipeMap == RecipeMaps.cutterRecipes || recipeMap == RecipeMaps.cutterFakeRecipes;
    }

    private static void replaceCondensateWithSource(PositionedStack positionedStack) {
        // GT recipe overlays use NEI fluid display items in the fixed RC-2 dependencies.
        FluidStack displayed = ItemUtils.getFluidFromDisplayStack(positionedStack.item);
        if (displayed == null || displayed.getFluid() == null || displayed.amount <= 0) return;

        FluidStack source;
        try { source = AssemblyCondensate.sourceFor(displayed); }
        catch (IllegalArgumentException | ArithmeticException unrelated) { return; }

        ItemStack replacement = ItemFluidDisplay.createStack(source);
        if (replacement == null) return;
        positionedStack.item = replacement;
        positionedStack.items = new ItemStack[] { replacement.func_77946_l() };
    }

    private static void replaceWithCatalystMarker(PositionedStack stack, Item marker) {
        ItemStack normalized = stack.item.func_77946_l();
        normalized.field_77994_a = 1;
        ItemStack encoded = HaloMarker.encode(marker, normalized);
        if (encoded == null) return;
        stack.item = encoded;
        stack.items = new ItemStack[] { encoded.func_77946_l() };
    }

    private static void preserveProgrammedCircuit(PositionedStack stack, boolean record) {
        // TT rejects circuits inside catalyst markers and reads their original item and damage.
        // NEE may pack either the displayed stack or a permutation, so tag both detached copies.
        preserveCircuit(stack.item, record);
        for (ItemStack permutation : stack.items) {
            if (isProgrammedCircuit(permutation)) preserveCircuit(permutation, record && isZeroInput(stack, permutation));
        }
    }

    private static void preserveCircuit(ItemStack circuit, boolean record) {
        circuit.field_77994_a = Math.max(1, circuit.field_77994_a);
        if (!record) return;
        if (!circuit.func_77942_o()) circuit.func_77982_d(new NBTTagCompound());
        circuit.func_77978_p().func_74774_a("erulJingweiCircuit", (byte)1);
    }

    private static boolean isProgrammedCircuit(ItemStack stack) {
        return stack != null && GTUtility.isAnyIntegratedCircuit(stack);
    }

    private static boolean isResearchData(ItemStack stack) {
        if (stack == null || stack.func_77973_b() == null) return false;
        ItemStack identity = stack.func_77946_l();
        identity.field_77994_a = 1;
        return AssemblyLineUtils.isItemDataStick(identity) || ItemList.Tool_DataOrb.isStackEqual(identity, false, true);
    }
}
