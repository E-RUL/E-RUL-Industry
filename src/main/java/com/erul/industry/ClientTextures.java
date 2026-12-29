package com.erul.industry;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;

@SideOnly(Side.CLIENT)
public final class ClientTextures {
    static void registerMatrix() {
        MinecraftForge.EVENT_BUS.register(new MatrixRenderer());
        EdenRenderer renderer=new EdenRenderer();
        MinecraftForge.EVENT_BUS.register(renderer);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(renderer);
        if (cpw.mods.fml.common.Loader.isModLoaded("NotEnoughItems")) RitualNEI.register();
    }
    static void register() { MinecraftForge.EVENT_BUS.register(new ClientTextures()); }

    @SubscribeEvent
    public void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        int units = WildfireFlight.units(gregtech.api.util.GTUtility.getFluidFromDisplayStack(event.itemStack));
        if (units > 0) {
            IndustryInk.WILDFIRE.title(event);
            event.toolTip.add("§a" + net.minecraft.util.StatCollector.func_74837_a("erulindustry.flight.units", units));
            return;
        }
        if (event.itemStack.func_77973_b() != gtnhlanth.common.register.LanthItemList.PARTICLE_ITEM
                || event.itemStack.func_77960_j() != BeamTransport.YAZI.getId() || event.toolTip.isEmpty()) return;
        IndustryInk.VOID.title(event);
        event.toolTip.subList(1, event.toolTip.size()).clear();
        event.toolTip.add("§dΨ · 未分类基本粒子");
        event.toolTip.add("静止质量 无法测定 · 电荷 观测结果不一致");
        event.toolTip.add("自旋 未知 · 未观测到衰变");
        event.toolTip.add("§8七次测量，八组结果。第八组数据早于实验开始。");
        event.toolTip.add("§7约束层可由原生束流加速器加速");
    }

    @SubscribeEvent
    public void stitch(TextureStitchEvent.Pre event) {
        if (event.map.func_130086_a() != 0) return;
        Industry.SERUM.setIcons(event.map.func_94245_a(Industry.ID + ":primal_serum"));
        Industry.STABILIZER.setIcons(event.map.func_94245_a(Industry.ID + ":stabilizer"));
        SubspaceMetals.HES_PLASMA.setIcons(event.map.func_94245_a(Industry.ID + ":hes_plasma"));
        SubspaceMetals.AUS_PLASMA.setIcons(event.map.func_94245_a(Industry.ID + ":aus_plasma"));
        Industry.BOUND_YAZI.setIcons(event.map.func_94245_a(Industry.ID + ":bound_yazi"));
        for (net.minecraftforge.fluids.Fluid fluid : Industry.WILDFIRE) {
            String sprite = fluid.getName().substring(Industry.ID.length() + 1);
            fluid.setIcons(event.map.func_94245_a(Industry.ID + ":" + sprite));
        }
        for (WildfireIntermediate stream : WildfireIntermediate.values()) {
            stream.fluid.setIcons(event.map.func_94245_a(Industry.ID + ":" + stream.sprite));
        }
    }
}
