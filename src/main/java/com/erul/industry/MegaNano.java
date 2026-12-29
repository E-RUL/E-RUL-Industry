package com.erul.industry;

import static gregtech.api.util.GTRecipeConstants.NANO_FORGE_TIER;
import static gregtech.api.util.GTRecipeConstants.PCB_NANITE_MATERIAL;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.metadata.PCBFactoryTierKey;
import gregtech.api.recipe.metadata.PCBFactoryUpgrade;
import gregtech.api.recipe.metadata.PCBFactoryUpgradeKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.tileentities.machines.multi.pcb.MTEPCBBioChamber;
import net.minecraft.item.ItemStack;

/** Star Etch uses only GT's native PCB and nanoforge prerequisites. */
final class MegaNano {
    private static ItemStack bioChamber;

    static boolean chamber(ItemStack s) {
        return s != null && bioChamber != null && GTUtility.areStacksEqual(s, bioChamber, true);
    }

    static FactoryCharge prepare(MegaIndustry m, RecipeMap<?> map, GTRecipe recipe) {
        if (map == RecipeMaps.nanoForgeRecipes && Math.max(recipe.mSpecialValue,
                recipe.getMetadataOrDefault(NANO_FORGE_TIER, 0)) > 4) return FactoryCharge.blocked("纳米锻炉最高 IV 级");
        if (map != RecipeMaps.pcbFactoryRecipes) return FactoryCharge.NONE;
        if (recipe.getMetadataOrDefault(PCBFactoryTierKey.INSTANCE, 1) > 3) return FactoryCharge.blocked("PCB 工厂最高 III 级");
        boolean bio = recipe.getMetadata(PCBFactoryUpgradeKey.INSTANCE) == PCBFactoryUpgrade.BIO;
        Materials need = recipe.getMetadata(PCB_NANITE_MATERIAL);
        if (need == null && !bio) return FactoryCharge.NONE;
        return new FactoryCharge() {
            public int available(int limit) {
                if (bio && !chamber(m.getControllerSlot())) return 0;
                if (need == null) return limit;
                for (MTEHatch h : m.auxiliaries) if (h instanceof MTEHatchNanite && h.isValid()) {
                    MTEHatchNanite bus = (MTEHatchNanite) h;
                    if (bus.getItemStack() != null && bus.getItemCount() > 0 && bus.getStoredNaniteMaterial() == need)
                        return limit;
                }
                return 0;
            }
            public boolean commit(int count) { return count > 0 && available(count) == count; }
            public void rollback() {}
            public String reason() {
                return bio && !chamber(m.getControllerSlot()) ? "主控槽需要 PCB 生物舱" : "蜂群仓需要 " + need;
            }
        };
    }

    static void publish() {
        for (IMetaTileEntity m : GregTechAPI.METATILEENTITIES) if (m instanceof MTEPCBBioChamber) {
            bioChamber = m.getStackForm(1);
            break;
        }
    }
}
