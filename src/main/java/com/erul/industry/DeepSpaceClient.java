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
            for (OrePrefixes form : new OrePrefixes[]{OrePrefixes.ingot, OrePrefixes.plate}) {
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
            // Only the approved ingot and plate sprites already contain the final colours.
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
            event.toolTip.add("§7" + StatCollector.func_74838_a("erulindustry.material." + key));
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
        event.toolTip.add("§7" + StatCollector.func_74838_a("erulindustry.material." + metal.key));
        if (metal.coolant > 0) {
            event.toolTip.add("§b" + StatCollector.func_74837_a("erulindustry.material.cooling", metal.coolant));
        }
    }
}
