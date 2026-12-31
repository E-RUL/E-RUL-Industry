package com.erul.industry;

import codechicken.nei.PositionedStack;
import codechicken.nei.guihook.GuiContainerManager;
import com.gtnewhorizons.modularui.api.math.Pos2d;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.api.util.GTRecipe;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import gregtech.nei.RecipeDisplayInfo;
import gtnhlanth.api.recipe.LanthanidesRecipeMaps;
import gtnhlanth.common.beamline.Particle;
import gtnhlanth.common.register.LanthItemList;
import gtnhlanth.common.tileentity.recipe.beamline.TargetChamberMetadata;
import java.util.Locale;
import net.minecraft.item.ItemStack;

/** 特殊格只展示粒子。物品、流体、常驻物和概率均由 GT 根据实际配方绘制。 */
final class StellarProcessesFrontend extends RecipeMapFrontend {
    StellarProcessesFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) { super(ui, nei); }

    @Override public Pos2d getSpecialItemPosition() { return new Pos2d(16, 24); }

    // GT 会把 mSpecialItems 加入 NEI 的 getIngredients()。粒子只绘制在输入行左侧的预留格，
    // 不进入 Shift 填充、超集成总成和 AE 样板的物品清单。首个输入格的坐标已包含 GT 窗口偏移。
    @Override @SideOnly(Side.CLIENT)
    public void drawNEIOverlays(CachedDefaultRecipe page) {
        super.drawNEIOverlays(page);
        TargetChamberMetadata beam = page.mRecipe.getMetadata(LanthanidesRecipeMaps.TARGET_CHAMBER_METADATA);
        if (beam == null || page.mInputs.isEmpty()) return;
        PositionedStack first = page.mInputs.get(0);
        GuiContainerManager.drawItem(first.relx - 18, first.rely, new ItemStack(LanthItemList.PARTICLE_ITEM, 1, beam.particleID));
    }

    @Override @SideOnly(Side.CLIENT)
    public void drawDescription(RecipeDisplayInfo info) {
        GTRecipe recipe = info.recipe;
        TargetChamberMetadata beam = recipe.getMetadata(LanthanidesRecipeMaps.TARGET_CHAMBER_METADATA);
        if (beam != null) {
            String particle = Particle.getParticleFromId(beam.particleID).getLocalisedName();
            info.drawText(String.format(Locale.ROOT, "每批需要 %s × %,d", particle, beam.amount));
            info.drawText("束流输入仓供给，同批共享一次");
            info.drawText(String.format(Locale.ROOT, "基础功率 %,d EU/t", recipe.mEUt));
        } else {
            info.drawText(String.format(Locale.ROOT, "每份耗电 %,d EU", (long) recipe.mEUt * recipe.mDuration));
            info.drawText(String.format(Locale.ROOT, "基础功率 %,d EU/t", recipe.mEUt));
            info.drawText(String.format(Locale.ROOT, "基础用时 %,d 刻", recipe.mDuration));
            info.drawText("提速不降低每份耗电");
        }
    }
}
