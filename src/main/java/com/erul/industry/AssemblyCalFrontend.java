package com.erul.industry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import gregtech.nei.RecipeDisplayInfo;

final class AssemblyCalFrontend extends RecipeMapFrontend {
    AssemblyCalFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) { super(ui, nei); }

    @Override @SideOnly(Side.CLIENT)
    protected void drawSpecialInfo(RecipeDisplayInfo info) {
        info.drawText("天枢研发后免电路印刻");
        info.drawText("同料多解请锁定产物或写经纬样板");
    }
}
