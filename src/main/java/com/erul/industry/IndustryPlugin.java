package com.erul.industry;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/** Loads Halo hooks and NAC rendering before Forge initializes the mods. */
public class IndustryPlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.erulindustry.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        List<String> names = new ArrayList<>();
        names.add("MixinHaloDrops");
        names.add("HaloLivingAccess");
        names.add("HaloPotionAccess");
        names.add("HaloDropAccess");
        names.add("HaloBlockDrops");
        names.add("MixinHaloNoAggro");
        names.add("MixinHaloLegacyNoAggro");
        names.add("MixinHaloServerReach");
        names.add("MixinHaloContainerReach");
        names.add("MixinHaloHandHarvest");
        names.add("MixinHaloVirtualHand");
        names.add("MixinErosionLife");
        names.add("MixinErosionDeath");

        if (cpw.mods.fml.relauncher.FMLLaunchHandler.side().isClient()) {
            names.add("MixinNacCasingIcon");
            names.add("MixinHaloVertical");
            names.add("MixinHaloBlockReach");
            names.add("MixinPulseCamera");
            names.add("MixinAnomalySky");
            names.add("MixinAnomalySound");
        }
        return names;
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[] { "com.erul.industry.HaloTransformer", "com.erul.industry.BeamTransformer" };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
