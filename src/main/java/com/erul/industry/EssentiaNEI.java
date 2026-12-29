package com.erul.industry;

import codechicken.nei.PositionedStack;
import codechicken.nei.api.API;
import codechicken.nei.recipe.TemplateRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.client.lib.UtilsFX;

public final class EssentiaNEI extends TemplateRecipeHandler {
    static void register() {
        EssentiaNEI handler = new EssentiaNEI();
        API.registerRecipeHandler(handler);
        API.registerUsageHandler(handler);
    }

    private final class Smelt extends CachedRecipe {
        final EssentiaWorks.Smelt recipe;
        Smelt(EssentiaWorks.Smelt recipe) { this.recipe = recipe; }
        @Override public PositionedStack getIngredient() { return new PositionedStack(recipe.mInputs[0], 7, 6); }
        @Override public PositionedStack getResult() { return null; }
    }

    @Override public String getRecipeName() { return "灵枢 · 源质冶炼"; }
    @Override public String getOverlayIdentifier() { return "erulindustry.essentia"; }
    @Override public String getGuiTexture() { return ""; }
    @Override public int recipiesPerPage() { return 1; }
    @Override public void loadUsageRecipes(ItemStack item) {
        gregtech.api.util.GTRecipe row = EssentiaWorks.recipe(item);
        if (row instanceof EssentiaWorks.Smelt) arecipes.add(new Smelt((EssentiaWorks.Smelt) row));
    }
    @Override public void drawBackground(int index) {}
    @Override public void drawForeground(int index) {
        EssentiaWorks.Smelt recipe = ((Smelt) arecipes.get(index)).recipe;
        net.minecraft.client.gui.FontRenderer font = Minecraft.func_71410_x().field_71466_p;
        font.func_78276_b("一件原料 · 源质直出", 27, 11, 0x303030);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        try {
            int at = 0;
            for (java.util.Map.Entry<String, Integer> e : recipe.aspects.entrySet()) {
                Aspect aspect = Aspect.getAspect(e.getKey());
                if (aspect == null || at >= 54) continue;
                UtilsFX.drawTag(3 + (at % 9) * 18, 28 + (at / 9) * 18, aspect, e.getValue(), 0, 0);
                at++;
            }
        } finally { GL11.glPopAttrib(); }
    }
}
