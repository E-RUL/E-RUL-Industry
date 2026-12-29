package com.erul.industry;

import codechicken.nei.PositionedStack;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.recipe.HandlerInfo;
import com.gtnewhorizons.modularui.api.math.Pos2d;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import gregtech.nei.RecipeDisplayInfo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

/** The centre icon is a drawing, with no slot or PositionedStack in NEI's transferable lists. */
final class MegaProcessFrontend extends RecipeMapFrontend {
    MegaProcessFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) { super(ui, nei); }

    // GT calls this hook before building the page. Dedicated servers inherit the base implementation.
    @Override @SideOnly(Side.CLIENT)
    protected NEIRecipePropertiesBuilder modifyNEIProperties(NEIRecipePropertiesBuilder nei) {
        return super.modifyNEIProperties(nei).handlerInfoCreator(MegaProcessFrontend::handler);
    }

    @SideOnly(Side.CLIENT)
    private static HandlerInfo.Builder handler(HandlerInfo.Builder builder) {
        return builder.setDisplayStack(GregTechAPI.METATILEENTITIES[31919].getStackForm(1))
            .setMaxRecipesPerPage(1).setWidth(186).setHeight(208).setWindowWidth(220);
    }

    static List<Pos2d> grid(int n, int x, int y, int columns) {
        List<Pos2d> slots = new ArrayList<>();
        for (int i = 0; i < n; i++) slots.add(new Pos2d(x + i % columns * 18, y + i / columns * 18));
        return slots;
    }

    @Override @SideOnly(Side.CLIENT)
    public void drawNEIOverlays(CachedDefaultRecipe page) {
        super.drawNEIOverlays(page);
        ItemStack tool = MegaChemistry.catalyst(page.mRecipe);
        if (tool == null || page.mInputs.isEmpty()) return;
        // Anchor to a real ingredient so GT's window offset also applies to fluid-only recipes.
        PositionedStack first = page.mInputs.get(0);
        int top = page.mRecipe.mInputs.length == 0 ? 79 : 5;
        GuiContainerManager.drawItem(first.relx + 84 - 5, first.rely + 12 - top, tool);
    }

    @Override @SideOnly(Side.CLIENT)
    protected void drawSpecialInfo(RecipeDisplayInfo info) {
        ItemStack tool = MegaChemistry.catalyst(info.recipe);
        if (tool == null) return;
        boolean bulk = info.recipeMap == MegaChemistry.QUANTUM;
        info.drawText(bulk ? "大宗催化剂仓 · 每种在制配方占一件" : "催化剂仓 · 常驻一件，免损耗");
        for (Object line : Minecraft.func_71410_x().field_71466_p.func_78271_c(tool.func_82833_r(), 170))
            info.drawText(line.toString());
        info.drawText(bulk ? "完工释放 · 全部物品与流体同时产出" : "专仓不入样板，普通原料照常扣除");
    }

    @Override public List<Pos2d> getItemInputPositions(int n) { return grid(n, 5, 5, 4); }
    @Override public List<Pos2d> getItemOutputPositions(int n) { return grid(n, 109, 5, 4); }
    @Override public List<Pos2d> getFluidInputPositions(int n) { return grid(n, 5, 79, 4); }
    @Override public List<Pos2d> getFluidOutputPositions(int n) { return grid(n, 109, 79, 4); }
}
