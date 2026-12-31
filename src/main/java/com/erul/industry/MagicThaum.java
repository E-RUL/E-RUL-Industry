package com.erul.industry;

import com.erul.industry.MagicThaumBatch.Table;
import gregtech.api.recipe.RecipeMap;
import java.util.Arrays;
import java.util.List;
import net.minecraft.item.ItemStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.CrucibleRecipe;
import thaumcraft.api.crafting.IArcaneRecipe;
import thaumcraft.api.crafting.InfusionEnchantmentRecipe;
import thaumcraft.api.crafting.InfusionRecipe;
import thaumcraft.api.crafting.ShapedArcaneRecipe;
import thaumcraft.api.crafting.ShapelessArcaneRecipe;

/** 许可由研发中心负责。只把服务端可复现、无玩家上下文的具体行交给 GT。 */
final class MagicThaum {
    private static RecipeMap<?> arcane, crucible, infusion;

    static void register() {
        arcane = MagicWorks.stage(0, "thaum_arcane", "奥术合成");
        crucible = MagicWorks.stage(0, "thaum_crucible", "坩埚炼金");
        infusion = MagicWorks.stage(0, "thaum_infusion", "神秘注魔");
        EssentiaWorks.map = MagicWorks.stage(0, "thaum_smelting", "源质冶炼");
    }

    static void publish() {
        Table workbench = new Table(arcane), kettle = new Table(crucible), altar = new Table(infusion);
        for (Object entry : ThaumcraftApi.getCraftingRecipes().toArray()) {
            Table target;
            if (entry instanceof IArcaneRecipe) target = workbench;
            else if (entry instanceof CrucibleRecipe) target = kettle;
            else if (entry instanceof InfusionRecipe || entry instanceof InfusionEnchantmentRecipe) target = altar;
            else continue;
            try {
                // 子类可能拷贝装备附魔、符文护盾、法杖配件等动态 NBT，不能照搬展示物。
                Class<?> type = entry.getClass();
                if (type == ShapedArcaneRecipe.class) {
                    ShapedArcaneRecipe r = (ShapedArcaneRecipe) entry;
                    target.queue(arcane(r, Arrays.asList(r.getInput())));
                } else if (type == ShapelessArcaneRecipe.class) {
                    ShapelessArcaneRecipe r = (ShapelessArcaneRecipe) entry;
                    target.queue(arcane(r, r.getInput()));
                } else if (type == CrucibleRecipe.class) target.queue(crucible((CrucibleRecipe) entry));
                else if (type == InfusionRecipe.class) target.queue(infusion((InfusionRecipe) entry));
                else target.skip();
            } catch (RuntimeException | LinkageError e) {
                target.skip();
            }
        }
        workbench.finish();
        kettle.finish();
        altar.finish();
    }

    private static void charge(MagicThaumBatch row, AspectList aspects, boolean vis) {
        if (aspects == null) throw new IllegalArgumentException("费用缺失");
        if (aspects.size() == 0) return;
        for (Aspect aspect : aspects.getAspects()) {
            int amount = aspects.getAmount(aspect);
            if (aspect == null || amount <= 0 || vis && !aspect.isPrimal())
                throw new IllegalArgumentException("无效魔力来源");
            if (vis) row.cost.vis(aspect.getTag(), amount);
            else row.cost.essentia(aspect.getTag(), amount);
        }
    }

    private static MagicThaumBatch arcane(IArcaneRecipe recipe, List<?> inputs) {
        MagicThaumBatch row = new MagicThaumBatch();
        row.output(recipe.getRecipeOutput());
        for (Object slot : inputs) if (slot != null) row.slot(slot, true);
        charge(row, recipe.getAspects(), true);
        return row;
    }

    private static MagicThaumBatch crucible(CrucibleRecipe recipe) {
        MagicThaumBatch row = new MagicThaumBatch();
        row.output(recipe.getRecipeOutput());
        // TC 的 catalyst 是反应原料。TileCrucible 每次抛出成品时扣一件和 50 mB 水。
        row.slot(recipe.catalyst, false);
        row.water = 50;
        charge(row, recipe.aspects, false);
        return row;
    }

    private static MagicThaumBatch infusion(InfusionRecipe recipe) {
        Object result = recipe.getRecipeOutput();
        if (!(result instanceof ItemStack)) throw new IllegalArgumentException("动态注魔");
        MagicThaumBatch row = new MagicThaumBatch();
        row.output((ItemStack) result);
        row.slot(recipe.getRecipeInput(), false);
        for (ItemStack part : recipe.getComponents()) row.slot(part, true);
        charge(row, recipe.getAspects(), false);
        row.ticks = 400;
        return row;
    }

}
