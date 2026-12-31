package com.erul.industry;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.Textures;
import gregtech.api.objects.ItemData;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.common.render.items.GeneratedMaterialRenderer;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class DeepSpaceClient {
    private final Map<Materials, DeepSpace> solids = new IdentityHashMap<>();
    private final Map<Fluid, DeepSpace> fluids = new IdentityHashMap<>();

    static void register() { MinecraftForge.EVENT_BUS.register(new DeepSpaceClient()); }

    private DeepSpaceClient() {
        for (DeepSpace alloy : DeepSpace.ALLOYS) index(alloy);
        index(DeepSpace.YARONG);
        GeneratedMaterialRenderer renderer = new CastingRenderer();
        for (DeepSpace metal : DeepSpace.COUPLED) {
            index(metal);
            for (OrePrefixes form : DeepSpace.MOLDS.keySet()) {
                if (form == OrePrefixes.block) continue; // Storage uses the block atlas.
                metal.material.mIconSet.mTextures[form.getTextureIndex()] =
                    Textures.ItemIcons.custom(Industry.ID, "metals/" + metal.key + "_" + form.name());
            }
            metal.material.renderer = renderer;
        }
    }

    private void index(DeepSpace metal) {
        fluids.put(metal.melt, metal);
        solids.put(metal.material, metal);
    }

    private static final class CastingRenderer extends GeneratedMaterialRenderer {
        @Override
        protected void renderRegularItem(ItemRenderType type, ItemStack stack, IIcon icon, boolean modulate) {
            // The coupled castings already contain the final colours.
            if (icon.func_94215_i().startsWith(Industry.ID + ":metals/")) {
                GL11.glColor3f(1, 1, 1);
                modulate = false;
            }
            super.renderRegularItem(type, stack, icon, modulate);
        }
    }

    @SubscribeEvent
    public void stitch(TextureStitchEvent.Pre event) {
        if (event.map.func_130086_a() != 0) return;
        DeepSpace.TRIFLUORIDE.setIcons(event.map.func_94245_a(Industry.ID + ":metals/hes_trifluoride"));
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        ItemData data = GTOreDictUnificator.getAssociation(event.itemStack);
        Materials material = data == null || data.mMaterial == null ? null : data.mMaterial.mMaterial;
        if (material != null && material == IndustryMetals.starTungsten) {
            IndustryInk.STELLAR.title(event);
            String key = data.mPrefix == OrePrefixes.ring ? "star_tungsten_ring" : "star_tungsten";
            describe(event, key);
            return;
        }
        DeepSpace metal = solids.get(material);
        if (metal == null) {
            FluidStack fluid = GTUtility.getFluidFromDisplayStack(event.itemStack);
            if (fluid == null) return;
            metal = fluids.get(fluid.getFluid());
        }
        if (metal == null) return;
        IndustryInk theme = IndustryInk.DEEP;
        for (DeepSpace coupled : DeepSpace.COUPLED) if (metal == coupled) {
            theme = IndustryInk.valueOf(metal.key.toUpperCase(java.util.Locale.ROOT));
            break;
        }
        theme.title(event);
        describe(event, metal.key);
    }

    private static void describe(ItemTooltipEvent event, String material) {
        String key = "erulindustry.material." + material;
        String text = StatCollector.func_74838_a(key);
        if (text != null && !text.trim().isEmpty() && !key.equals(text)) event.toolTip.add("§7" + text);
    }
}
