package com.erul.industry;

import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

/** Preview controllers. No inventories, structure or process until the UV route is defined. */
final class UVController extends MetaTileEntity {
    private final SubspaceBlocks.Front face;

    static void register() {
        for (int id = 31906; id <= 31907; id++) {
            if (GregTechAPI.METATILEENTITIES[id] != null) throw new IllegalStateException("Occupied UV ID " + id);
        }
        new UVController(31906, "erulindustry.veil_resonator", "Veil Resonator", SubspaceBlocks.Front.RESONATOR);
        new UVController(31907, "erulindustry.void_inducer", "Void Matter Inducer", SubspaceBlocks.Front.INDUCER);
    }

    private UVController(int id, String name, String title, SubspaceBlocks.Front face) {
        super(id, name, title, 0);
        this.face = face;
    }
    private UVController(String name, SubspaceBlocks.Front face) {
        super(name, 0);
        this.face = face;
    }
    @Override public UVController newMetaEntity(IGregTechTileEntity base) { return new UVController(mName, face); }
    @Override public void saveNBTData(net.minecraft.nbt.NBTTagCompound tag) {}
    @Override public void loadNBTData(net.minecraft.nbt.NBTTagCompound tag) {}
    @Override public byte getTileEntityBaseType() { return 0; }
    @Override public boolean isElectric() { return false; }
    @Override public boolean isFacingValid(ForgeDirection f) { return f != ForgeDirection.UNKNOWN && f.offsetY == 0; }
    @Override public boolean allowPutStack(IGregTechTileEntity b, int i, ForgeDirection f, ItemStack s) { return false; }
    @Override public boolean allowPullStack(IGregTechTileEntity b, int i, ForgeDirection f, ItemStack s) { return false; }
    @Override public String[] getDescription() {
        return new String[]{net.minecraft.util.StatCollector.func_74838_a("erulindustry.uv.preview")};
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity b, ForgeDirection side, ForgeDirection front,
            int color, boolean active, boolean redstone) {
        return new ITexture[]{side == front ? face.texture(active) : gregtech.api.enums.Textures.BlockIcons.MACHINE_CASINGS[8][0]};
    }
}
