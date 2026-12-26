package com.erul.industry;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.TemplateRecipeHandler;
import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.MatrixScreen.tr;

/** Display only. Neither outcome is an executable generic machine recipe. */
public final class RitualNEI extends TemplateRecipeHandler {
    public static void register(){
        RitualNEI handler=new RitualNEI();
        codechicken.nei.api.API.registerRecipeHandler(handler);
        codechicken.nei.api.API.registerUsageHandler(handler);
    }
    private final class Entry extends CachedRecipe {
        @Override public List<PositionedStack> getIngredients(){
            return Arrays.asList(new PositionedStack(BloodsteelRecipes.infusion.mInputs[0],6,5),
                new PositionedStack(MatrixBlocks.CONTROLLER.func_77946_l(),49,5));
        }
        @Override public PositionedStack getResult(){return new PositionedStack(BloodsteelRecipes.infusion.mOutputs[0],110,5);}
        @Override public List<PositionedStack> getOtherStacks(){
            return Arrays.asList(new PositionedStack((ItemStack)BloodsteelRecipes.infusion.mSpecialItems,143,5));
        }
    }
    @Override public void loadCraftingRecipes(ItemStack stack){
        if(stack.func_77973_b()==AWAKENED_STEM_CELL.item() || stack.func_77973_b()==RAMPANT_STEM_CELL.item()) arecipes.add(new Entry());
    }
    @Override public void loadUsageRecipes(ItemStack stack){
        if(stack.func_77973_b()==PRIMAL_STEM_CELL.item() || stack.func_77969_a(MatrixBlocks.CONTROLLER))
            arecipes.add(new Entry());
    }
    @Override public String getRecipeName(){return tr("ritual");}
    @Override public String getGuiTexture(){return "textures/gui/container/generic_54.png";}
    @Override public void drawBackground(int recipe){
        Gui.func_73734_a(0,0,166,78,0xff201e28);
        for(int x:new int[]{6,49,110,143})Gui.func_73734_a(x-1,4,x+17,22,0xff514042);
    }
    @Override public void drawExtras(int recipe){
        net.minecraft.client.gui.FontRenderer font=Minecraft.func_71410_x().field_71466_p;
        font.func_78276_b("→",30,9,0xffedc173);
        font.func_78276_b("→",81,9,0xffedc173);
        font.func_78276_b("/",132,9,0xffedc173);
        font.func_78276_b(tr("neiOrb")+"   "+BloodsteelRecipes.infusion.mDuration/20.0+" s",5,25,0xffedc173);
        font.func_78276_b(Ritual.startingLP+" + "+Ritual.unitLP+" × n LP",5,37,0xfff4ece6);
        font.func_78276_b("UHV    "+BloodsteelRecipes.infusion.mEUt+" EU/t",5,61,0xffedc173);
        font.func_78276_b(tr("neiRisk")+" "+Ritual.risk/100.0+"%",5,49,0xffff9992);
    }
}
