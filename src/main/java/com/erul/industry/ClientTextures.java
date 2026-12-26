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
    public void stitch(TextureStitchEvent.Pre event) {
        if (event.map.func_130086_a() != 0) return;
        Industry.SERUM.setIcons(event.map.func_94245_a(Industry.ID + ":primal_serum"));
        Industry.STABILIZER.setIcons(event.map.func_94245_a(Industry.ID + ":stabilizer"));
    }
}
