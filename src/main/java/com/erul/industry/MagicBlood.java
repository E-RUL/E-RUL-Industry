package com.erul.industry;

import WayofTime.alchemicalWizardry.api.alchemy.AlchemyRecipe;
import WayofTime.alchemicalWizardry.api.alchemy.AlchemyRecipeRegistry;
import WayofTime.alchemicalWizardry.api.altarRecipeRegistry.AltarRecipe;
import WayofTime.alchemicalWizardry.api.altarRecipeRegistry.AltarRecipeRegistry;
import WayofTime.alchemicalWizardry.api.bindingRegistry.BindingRecipe;
import WayofTime.alchemicalWizardry.api.bindingRegistry.BindingRegistry;
import WayofTime.alchemicalWizardry.api.rituals.Rituals;
import WayofTime.alchemicalWizardry.common.rituals.RitualEffectBinding;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import org.apache.logging.log4j.LogManager;

/** 仅由 MagicWorks 在血魔法已加载时调用。原表直到 loadComplete 才稳定。 */
final class MagicBlood {
    private static RecipeMap<?> altar, alchemy, binding;

    static void register() {
        altar = MagicWorks.stage(1, "blood_altar", "血祭坛");
        alchemy = MagicWorks.stage(1, "blood_alchemy", "血魔法炼金术");
        binding = MagicWorks.stage(1, "blood_binding", "绑定仪式");
    }

    static void publish() {
        int altars = 0, mixtures = 0, bindings = 0;
        for (AltarRecipe r : AltarRecipeRegistry.altarRecipes) {
            if (r == null || r.getClass() != AltarRecipe.class || r.getCanBeFilled()) continue;
            int lp = r.getLiquidRequired(), rate = r.getConsumptionRate(), tier = r.getMinTier();
            ItemStack in = r.getRequiredItem(), out = r.getResult();
            if (!concrete(in) || !concrete(out) || lp <= 0 || rate <= 0 || tier < 1 || tier > 6) continue;
            // TEAltar 按每个实体收费并成倍出料。排除同阶被更靠前条目遮挡的配方。
            if (AltarRecipeRegistry.getAltarRecipeForItemAndTier(in, tier) != r) continue;
            if (MagicWorks.add(altar, GTValues.RA.stdBuilder().itemInputsUnified(one(in))
                    .itemOutputs(out.func_77946_l()).nbtSensitive().duration(1 + (lp - 1) / rate)
                    .eut(TierEU.RECIPE_UHV), new MagicCost().lp(lp).note("原祭坛等级 " + tier))) altars++;
        }
        // 工程的 SRG 编译桩不含 Forge 注入的 Item 重载，运行时反射读取一次。
        try {
            Method has = Item.class.getMethod("hasContainerItem", ItemStack.class);
            Method get = Item.class.getMethod("getContainerItem", ItemStack.class);
            for (AlchemyRecipe r : AlchemyRecipeRegistry.recipes) {
                if (r == null || r.getClass() != AlchemyRecipe.class) continue;
                try {
                    if (mixture(r, has, get)) mixtures++;
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                    LogManager.getLogger(Industry.ID).warn("灵枢跳过无法安全结算的血魔法炼金配方", ex);
                }
            }
        } catch (NoSuchMethodException ex) {
            LogManager.getLogger(Industry.ID).warn("未找到 Forge 容器接口，已停用血魔法炼金术", ex);
        }

        // 激活一次，投料当刻收一次刷新费，随后倒计时直到仪式自行关闭。
        Rituals ritual = Rituals.ritualMap.get("AW006Binding");
        if (ritual != null && ritual.effect instanceof RitualEffectBinding) {
            int start = ritual.actCost, tick = ritual.effect.getCostPerRefresh();
            int duration = ritual.effect.getInitialCooldown();
            if (start >= 0 && tick >= 0 && start <= Integer.MAX_VALUE - tick && duration > 0) {
                for (BindingRecipe r : BindingRegistry.bindingRecipes) {
                    if (r == null || r.getClass() != BindingRecipe.class || !concrete(r.requiredItem)
                            || !concrete(r.getResult())) continue;
                    int index = BindingRegistry.getIndexForItem(r.requiredItem);
                    if (index < 0 || BindingRegistry.bindingRecipes.get(index) != r) continue;
                    if (MagicWorks.add(binding, GTValues.RA.stdBuilder().itemInputsUnified(one(r.requiredItem))
                            .itemOutputs(r.getResult().func_77946_l()).nbtSensitive()
                            .duration(duration).eut(TierEU.RECIPE_UHV), new MagicCost().lp(start + tick))) bindings++;
                }
            }
        }
        LogManager.getLogger(Industry.ID).info("灵枢血魔法已接入血祭坛 {}、炼金术 {}、绑定仪式 {} 条",
            new Object[]{altars, mixtures, bindings});
    }

    private static boolean mixture(AlchemyRecipe r, Method has, Method get) throws ReflectiveOperationException {
        ItemStack[] recipe = r.getRecipe();
        int rate = r.getAmountNeeded(), level = r.getOrbLevel();
        if (recipe == null || recipe.length > 5 || rate < 0 || rate > Integer.MAX_VALUE / 100
                || level < 1 || level > 6) return false;
        List<ItemStack> inputs = new ArrayList<>(), outputs = new ArrayList<>();
        ItemStack result = r.getResult();
        if (!concrete(result)) return false;
        outputs.add(result.func_77946_l());
        for (ItemStack ingredient : recipe) {
            if (ingredient == null) continue;
            if (ingredient.func_77973_b() == null || ingredient.field_77994_a < 1) return false;
            ItemStack stack = one(ingredient);
            Item item = stack.func_77973_b();
            // TEWritingTable 每个配方槽消耗一件，只有该工作台处理 Forge 容器。
            if (!concrete(stack)) {
                // 固定为有效的零损耗实物，避免不同通配槽重复命中同一件材料。
                if (stack.func_77960_j() != OreDictionary.WILDCARD_VALUE) return false;
                stack.func_77964_b(0);
            }
            if (Boolean.TRUE.equals(has.invoke(item, stack))) {
                ItemStack returned = (ItemStack) get.invoke(item, stack.func_77946_l());
                if (returned != null) {
                    if (!concrete(returned) || returned.field_77994_a != 1) return false;
                    outputs.add(returned.func_77946_l());
                }
            }
            inputs.add(stack);
        }
        // 原表给每点进度的费用，工作台和原生 NEI 都以 100 点结算。
        return !inputs.isEmpty() && MagicWorks.add(alchemy,
            GTValues.RA.stdBuilder().itemInputsUnified(inputs.toArray(new ItemStack[0]))
                .itemOutputs(outputs.toArray(new ItemStack[0])).nbtSensitive().duration(100)
                .eut(TierEU.RECIPE_UHV), new MagicCost().lp(rate * 100, level));
    }

    private static boolean concrete(ItemStack stack) {
        return stack != null && stack.func_77973_b() != null && stack.field_77994_a > 0
            && stack.func_77960_j() >= 0 && stack.func_77960_j() != OreDictionary.WILDCARD_VALUE;
    }

    private static ItemStack one(ItemStack source) {
        ItemStack stack = source.func_77946_l();
        stack.field_77994_a = 1;
        return stack;
    }
}
