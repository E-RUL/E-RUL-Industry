package com.erul.industry;

import codechicken.nei.PositionedStack;
import codechicken.nei.api.API;
import codechicken.nei.recipe.TemplateRecipeHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.ItemList;
import gregtech.api.util.GTRecipe;
import gtnhintergalactic.recipe.IGRecipeMaps;
import gtnhintergalactic.recipe.SpaceMiningData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

/** Show the bonus against live asteroid recipes. Their native output weights remain independent. */
@SideOnly(Side.CLIENT)
public final class StarDiscoveryNEI extends TemplateRecipeHandler {
    static void register() {
        StarDiscoveryNEI handler = new StarDiscoveryNEI();
        API.registerRecipeHandler(handler);
        API.registerUsageHandler(handler);
    }

    private final class Mission extends CachedRecipe {
        final GTRecipe recipe;
        final List<PositionedStack> inputs = new ArrayList<>();

        Mission(GTRecipe recipe) {
            this.recipe = recipe;
            inputs.add(new PositionedStack(ItemList.SpaceElevatorModuleMinerT3.get(1), 5, 4));
            int x = 30;
            for (ItemStack input : recipe.mInputs) {
                ItemStack stack = input.func_77946_l();
                if (stack.field_77994_a == 0) stack.field_77994_a = 1;
                inputs.add(new PositionedStack(stack, x, 4));
                x += 18;
            }
        }

        @Override public List<PositionedStack> getIngredients() { return inputs; }
        @Override public PositionedStack getResult() { return new PositionedStack(IndustryMetals.fragment(1), 145, 4); }
    }

    @Override public void loadCraftingRecipes(ItemStack stack) {
        if (StarMining.fragment(stack)) missions(null);
    }

    @Override public void loadUsageRecipes(ItemStack stack) {
        missions(stack);
    }

    private void missions(ItemStack ingredient) {
        boolean all = ingredient == null || ingredient.func_77969_a(ItemList.SpaceElevatorModuleMinerT3.get(1));
        for (GTRecipe recipe : IGRecipeMaps.spaceMiningRecipes.getAllRecipes()) {
            if (!StarMining.canDiscover(recipe, recipe.getMetadata(IGRecipeMaps.SPACE_MINING_DATA))) continue;
            if (all) {
                arecipes.add(new Mission(recipe));
            } else {
                for (ItemStack input : recipe.mInputs) {
                    if (ingredient.func_77969_a(input)) {
                        arecipes.add(new Mission(recipe));
                        break;
                    }
                }
            }
        }
    }

    @Override public String getRecipeName() { return StatCollector.func_74838_a("erul.star.discovery"); }
    @Override public String getGuiTexture() { return "textures/gui/container/generic_54.png"; }

    @Override public void drawBackground(int index) {
        Gui.func_73734_a(0, 0, 166, 65, 0xff1b2331);
        Mission mission = (Mission) arecipes.get(index);
        for (PositionedStack input : mission.inputs) {
            Gui.func_73734_a(input.relx - 1, 3, input.relx + 17, 21, 0xff465366);
        }
        Gui.func_73734_a(144, 3, 162, 21, 0xff67523e);
    }

    @Override public void drawExtras(int index) {
        GTRecipe recipe = ((Mission) arecipes.get(index)).recipe;
        SpaceMiningData data = recipe.getMetadata(IGRecipeMaps.SPACE_MINING_DATA);
        int first = Math.max(StarMining.NEAR, data.minDistance);
        int last = Math.min(StarMining.FAR, data.maxDistance);
        String chance = 100.0 / StarMining.ONE_IN + "%";
        Minecraft.func_71410_x().field_71466_p.func_78276_b("+ " + chance, 96, 8, 0xfff0c783);
        line(23, data.getAsteroidNameLocalized() + "  ·  " + first + "–" + last, 0xffc0dcff);
        line(33, StatCollector.func_74838_a("erul.star.per_job"), 0xfff0c783);
        line(43, recipe.mEUt + " EU/t   ·   " + recipe.mDuration + " t", 0xffeeeeee);
        line(53, StatCollector.func_74837_a("erul.star.plasma", data.computation), 0xffeeeeee);
    }

    private static void line(int y, String text, int color) {
        FontRenderer font = Minecraft.func_71410_x().field_71466_p;
        float scale = Math.min(1.0f, 158.0f / Math.max(1, font.func_78256_a(text)));
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(4, y, 0);
            GL11.glScalef(scale, scale, 1.0f);
            font.func_78276_b(text, 0, 0, color);
        } finally {
            GL11.glPopMatrix();
        }
    }
}
