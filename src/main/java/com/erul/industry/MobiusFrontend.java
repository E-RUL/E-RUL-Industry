package com.erul.industry;

import com.gtnewhorizons.modularui.api.math.Pos2d;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import java.util.List;
import net.minecraft.item.ItemStack;

/** One particle icon in the input column. Its quantity is a rate-independent beam debit. */
final class MobiusFrontend extends RecipeMapFrontend {
    MobiusFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) { super(ui, nei); }

    @Override public Pos2d getSpecialItemPosition() { return new Pos2d(52, 42); }

    @Override @SideOnly(Side.CLIENT)
    public List<String> handleNEIItemTooltip(ItemStack stack, List<String> lines, CachedDefaultRecipe page) {
        List<String> tooltip = super.handleNEIItemTooltip(stack, lines, page);
        Object beam = page.mRecipe.mSpecialItems;
        if (beam instanceof ItemStack && ((ItemStack)beam).func_77969_a(stack)) {
            tooltip.add("§d束流输入 · " + page.mRecipe.mSpecialValue + " Ψ / 批");
            tooltip.add(page.mRecipe.mFluidInputs.length == 2
                ? "§7双液耦合 · 仅接受束流输入仓供给" : "§7束流输入仓供给 · 可用旧库存抵扣");
        }
        return tooltip;
    }
}
