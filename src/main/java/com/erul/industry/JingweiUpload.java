package com.erul.industry;

import appeng.api.AEApi;
import appeng.api.storage.data.IAEStackType;
import appeng.api.util.IInterfaceViewable;
import appeng.util.item.AEFluidStackType;
import appeng.util.item.AEItemStackType;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

/** Only the master owns a grid node and a pattern inventory. */
public interface JingweiUpload extends IInterfaceViewable {
    static void register() {
        AEApi.instance().registries().interfaceTerminal().register(Jingwei.class);
    }

    @Override default IInventory getPatterns() { return ((Jingwei)this).uploadSlots; }
    @Override default int numSlots() { return ((Jingwei)this).visibleCapacity(); }
    @Override default int rowSize() { return 8; }
    @Override default int rows() { return (numSlots() + rowSize() - 1) / rowSize(); }
    @Override default TileEntity getTileEntity() { return (TileEntity)((Jingwei)this).getBaseMetaTileEntity(); }
    @Override default boolean shouldDisplay() { return ((Jingwei)this).operational(); }
    @Override default boolean allowsPatternOptimization() { return false; }
    @Override default boolean isCraftingPatternProvider() { return false; }
    @Override default IAEStackType<?>[] getSupportedStackTypes() {
        if (cpw.mods.fml.common.Loader.isModLoaded("thaumicenergistics"))
            return new IAEStackType<?>[]{AEItemStackType.ITEM_STACK_TYPE, AEFluidStackType.FLUID_STACK_TYPE,
                EssentiaWorks.Network.type()};
        return new IAEStackType<?>[]{AEItemStackType.ITEM_STACK_TYPE, AEFluidStackType.FLUID_STACK_TYPE};
    }
    @Override default String getRawName() {
        Jingwei master = (Jingwei)this;
        return master.alias.isEmpty() ? master.getLocalName() : master.alias;
    }
    @Override default IChatComponent getNameSuffix() {
        TileEntity base = getTileEntity();
        if (base == null || base.func_145831_w() == null) return null;
        return new ChatComponentText(" [" + base.func_145831_w().field_73011_w.field_76574_g
            + " / " + base.field_145851_c + ", " + base.field_145848_d + ", " + base.field_145849_e + "]");
    }
    @Override default String getName() {
        IChatComponent coords = getNameSuffix();
        return getRawName() + (coords == null ? "" : coords.func_150260_c());
    }
    @Override default ItemStack getSelfRep() { return ((Jingwei)this).getStackForm(1L); }
    @Override default ItemStack getDisplayRep() { return getSelfRep(); }
}
