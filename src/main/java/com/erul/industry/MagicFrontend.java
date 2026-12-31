package com.erul.industry;

import codechicken.nei.PositionedStack;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.guihook.IContainerTooltipHandler;
import codechicken.nei.recipe.GuiRecipe;
import com.gtnewhorizons.modularui.api.ModularUITextures;
import com.gtnewhorizons.modularui.api.drawable.IDrawable;
import com.gtnewhorizons.modularui.api.forge.IItemHandlerModifiable;
import com.gtnewhorizons.modularui.api.screen.ModularWindow;
import com.gtnewhorizons.modularui.common.widget.SlotWidget;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.gui.modularui.GTUITextures;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.api.util.GTRecipe;
import gregtech.nei.GTNEIDefaultHandler;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import gregtech.nei.GTNEIDefaultHandler.NEITemplateContext;
import gregtech.nei.RecipeDisplayInfo;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.lwjgl.opengl.GL11;

/** GT owns ingredients, alternatives, amounts, chances and transfer. Only their coordinates change. */
final class MagicFrontend extends RecipeMapFrontend {
    MagicFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) {
        // A default GT transfer rectangle would steal R/U over the second row of ingredients.
        super(ui.useProgressBar(false).clearNEITransferRects()
            .addNEITransferRect(new java.awt.Rectangle(5, 11, 0, 0)), nei);
    }

    @Override @SideOnly(Side.CLIENT)
    public ModularWindow.Builder createNEITemplate(NEITemplateContext context) {
        ModularWindow.Builder window = ModularWindow.builder(neiProperties.recipeBackgroundSize)
            .setBackground((x, y, w, h, t) -> {
                CachedDefaultRecipe page = context.recipeSupplier.get();
                if (page != null) background(page, context.progressSupplier.get());
            });
        slots(window, context.itemInputsInventory);
        slots(window, context.fluidInputsInventory);
        slots(window, context.itemOutputsInventory);
        slots(window, context.fluidOutputsInventory);
        return window;
    }

    @SideOnly(Side.CLIENT)
    private static void slots(ModularWindow.Builder window, IItemHandlerModifiable inventory) {
        for (int i = 0; i < inventory.getSlots(); i++)
            window.widget(SlotWidget.phantom(inventory, i).setBackground(IDrawable.EMPTY).setPos(0, 0).setSize(18, 18));
    }

    private static MagicLayout layout(GTRecipe r) {
        return new MagicLayout(r.mInputs.length, r.mFluidInputs.length, r.mOutputs.length, r.mFluidOutputs.length);
    }

    @Override @SideOnly(Side.CLIENT)
    public void prepareRecipe(CachedDefaultRecipe page) {
        MagicLayout grid = layout(page.mRecipe);
        position(grid.inputs, page.mInputs);
        position(grid.outputs, page.mOutputs);
    }

    @SideOnly(Side.CLIENT)
    private static void position(MagicLayout.Side side, List<PositionedStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            PositionedStack stack = stacks.get(i);
            stack.relx = side.x(i) + 1;
            stack.rely = side.y(i) + 1;
        }
    }

    @SideOnly(Side.CLIENT)
    private void background(CachedDefaultRecipe page, float progress) {
        MagicLayout grid = layout(page.mRecipe);
        GTUITextures.BACKGROUND_NEI_SINGLE_RECIPE.draw(0, 0, MagicLayout.WIDTH, grid.height);
        frames(grid.inputs, page.mInputs);
        frames(grid.outputs, page.mOutputs);
        int y = grid.height / 2 - 9;
        // GT copies the transfer rectangle for each handler. The page limit is one.
        if (Minecraft.func_71410_x().field_71462_r instanceof GuiRecipe) {
            GuiRecipe<?> gui = (GuiRecipe<?>)Minecraft.func_71410_x().field_71462_r;
            if (gui.getHandler() instanceof GTNEIDefaultHandler) {
                GTNEIDefaultHandler gt = (GTNEIDefaultHandler)gui.getHandler();
                if (gt.getRecipeMap().getFrontend() == this && gt.transferRects.size() == 1)
                    gt.transferRects.getFirst().getRect().setBounds(grid.arrow, y, 20, 18);
            }
        }
        GTUITextures.PROGRESSBAR_ARROW.drawSubArea(grid.arrow, y, 20, 18, 0, 0, 1, .5f);
        GTUITextures.PROGRESSBAR_ARROW.drawSubArea(grid.arrow, y, 20 * progress, 18, 0, .5f, progress, 1);
    }

    @SideOnly(Side.CLIENT)
    private static void frames(MagicLayout.Side side, List<PositionedStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            PositionedStack stack = stacks.get(i);
            (i < side.items ? ModularUITextures.ITEM_SLOT : ModularUITextures.FLUID_SLOT)
                .draw(stack.relx - 1, stack.rely - 1, 18, 18);
        }
    }

    @Override @SideOnly(Side.CLIENT)
    public void drawDescription(RecipeDisplayInfo info) {
        // Advance GT's own cursor to just below the real slots, including its debug hover area.
        int start = layout(info.recipe).height + 4;
        if (info.getYPos() != start) info.drawText(" ", start - info.getYPos());
        drawEnergyInfo(info);
        drawDurationInfo(info);
        info.drawText("所需研究　" + MagicWorks.title(info.recipeMap), 11);
        MagicCost.Price price = info.recipe.getMetadata(MagicWorks.PRICE);
        if (price == null) {
            info.drawText("缺少配方费用");
            return;
        }
        if (price.tier > 0) info.drawText("绑定气血宝珠　至少 " + price.tier + " 阶", 11);
        for (Map.Entry<String, Integer> e : price.normal.entrySet()) {
            String key = e.getKey();
            String n = MagicLayout.quantity(e.getValue(), false);
            if (MagicCost.LP.equals(key)) info.drawText("生命精华　" + n + " LP", 11);
            if (MagicCost.MANA.equals(key)) info.drawText("魔力　" + n + " Mana", 11);
            if (MagicCost.ALTAR.equals(key)) info.drawText("祭坛能量　" + n, 11);
        }
        for (String note : price.notes) info.drawText(note, 11);
        if (MagicWorks.loaded(0)) Aspects.draw(info, price);
    }

    @SideOnly(Side.CLIENT)
    static void registerTooltips() { GuiContainerManager.addTooltipHandler(new Aspects()); }

    /** No phantom items. Keep all Thaumcraft client calls out of the server and the other schools. */
    @SideOnly(Side.CLIENT)
    private static final class Aspects implements IContainerTooltipHandler {
        private static GTRecipe visible;
        private static final List<Charge> shown = new ArrayList<>();
        private static MagicLayout.Charges flow;
        private static int top;

        private static final class Charge {
            final thaumcraft.api.aspects.Aspect aspect;
            final boolean vis;
            final String amount;
            final int width;

            Charge(String tag, int units, boolean vis, FontRenderer font) {
                this.aspect = thaumcraft.api.aspects.Aspect.getAspect(tag);
                this.vis = vis;
                amount = "×" + MagicLayout.quantity(units, vis);
                width = 18 + font.func_78256_a(amount);
            }

            String tip() {
                String name = aspect == null ? "未知要素" : aspect.getLocalizedDescription();
                if (name.startsWith("tc.aspect.")) name = "未知要素";
                int comma = name.indexOf(',');
                if (comma > 0) name = name.substring(0, comma);
                return name + (vis ? " Vis　" : "源质　") + amount;
            }
        }

        static void draw(RecipeDisplayInfo info, MagicCost.Price price) {
            visible = null;
            shown.clear();
            FontRenderer font = Minecraft.func_71410_x().field_71466_p;
            collect(price, MagicCost.ESSENCE, false, font);
            int firstVis = shown.size();
            collect(price, MagicCost.VIS, true, font);
            if (shown.isEmpty()) return;
            int[] widths = new int[shown.size()];
            for (int i = 0; i < widths.length; i++) widths[i] = shown.get(i).width;
            top = info.getYPos() + 1;
            flow = new MagicLayout.Charges(widths, firstVis, MagicLayout.LIMIT - top);
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(5, top, 0);
                GL11.glScalef(flow.scale, flow.scale, 1);
                for (int i = 0; i < widths.length; i++) {
                    Charge c = shown.get(i);
                    int x = flow.x[i], y = flow.y[i];
                    if (i == 0 || i == firstVis) font.func_78276_b(c.vis ? "Vis" : "源质", 0, y + 4, 0x303030);
                    if (c.aspect == null) font.func_78276_b("?", x + 5, y + 4, 0x703030);
                    else {
                        // TC 4.2.3.5's three-argument overload explicitly requests grayscale.
                        thaumcraft.client.lib.UtilsFX.drawTag(x, y, c.aspect, 0, 0, 0);
                        // drawTag unconditionally enables scene lighting on return.
                        GL11.glDisable(GL11.GL_LIGHTING);
                    }
                    font.func_78276_b(c.amount, x + 18, y + 4, 0x202020);
                }
            } finally {
                GL11.glPopMatrix();
                GL11.glPopAttrib();
            }
            info.drawText(" ", 1 + (int)Math.ceil(flow.rows * 19 * flow.scale));
            visible = info.recipe;
        }

        private static void collect(MagicCost.Price price, String prefix, boolean vis, FontRenderer font) {
            for (Map.Entry<String, Integer> e : price.normal.entrySet())
                if (e.getKey().startsWith(prefix))
                    shown.add(new Charge(e.getKey().substring(prefix.length()), e.getValue(), vis, font));
        }

        @Override public List<String> handleTooltip(GuiContainer screen, int x, int y, List<String> lines) {
            if (visible == null || !(screen instanceof GuiRecipe)) return lines;
            GuiRecipe<?> gui = (GuiRecipe<?>)screen;
            if (!(gui.getHandler() instanceof GTNEIDefaultHandler)) return lines;
            GTNEIDefaultHandler gt = (GTNEIDefaultHandler)gui.getHandler();
            if (!(gt.getRecipeMap().getFrontend() instanceof MagicFrontend)) return lines;
            for (int page : gui.getRecipeIndices()) {
                if (page < 0 || page >= gt.arecipes.size()) continue;
                Object cached = gt.arecipes.get(page);
                if (!(cached instanceof CachedDefaultRecipe) || ((CachedDefaultRecipe)cached).mRecipe != visible) continue;
                Point p = gui.getRecipeMousePosition(page);
                float px = (p.x - 5) / flow.scale, py = (p.y - top) / flow.scale;
                for (int i = 0; i < shown.size(); i++) {
                    if (px < flow.x[i] || px >= flow.x[i] + shown.get(i).width
                        || py < flow.y[i] || py >= flow.y[i] + 16) continue;
                    lines.add(shown.get(i).tip());
                    return lines;
                }
            }
            return lines;
        }
    }
}
