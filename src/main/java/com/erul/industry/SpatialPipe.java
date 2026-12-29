package com.erul.industry;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.HarvestTool;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaPipeEntity;
import gregtech.api.render.TextureFactory;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** A passive, uncoloured GT pipe. All inventory lives at the two endpoints. */
public final class SpatialPipe extends MetaPipeEntity {
    static final int ID = 31903;
    static final int NETWORK_LIMIT = 256;
    static ItemStack item;

    static void register() {
        if (GregTechAPI.METATILEENTITIES[ID] != null) throw new IllegalStateException("MTE occupied " + ID);
        item = new SpatialPipe(ID).getStackForm(1);
    }

    private SpatialPipe(int id) { super(id, "erulindustry.spatial_pipe", 0); }
    private SpatialPipe(String name) { super(name, 0); }
    @Override public SpatialPipe newMetaEntity(IGregTechTileEntity b) { return new SpatialPipe(mName); }
    @Override public byte getTileEntityBaseType() { return HarvestTool.WrenchPipeLevel0.toTileEntityBaseType(); }
    @Override public float getCollisionThickness() { return 0.375f; }
    @Override public boolean renderInside(ForgeDirection side) { return false; }
    @Override public boolean allowPullStack(IGregTechTileEntity b, int slot, ForgeDirection s, ItemStack i) { return false; }
    @Override public boolean allowPutStack(IGregTechTileEntity b, int slot, ForgeDirection s, ItemStack i) { return false; }
    @Override public void saveNBTData(NBTTagCompound n) {}
    @Override public void loadNBTData(NBTTagCompound n) {}
    @Override public String[] getDescription() {
        return new String[]{"两端分别接虚能输出仓和虚能输入仓的正面，可转弯、分支。",
            "无需染色，覆板封口。断管或区块卸载时停输。"};
    }
    @Override public ITexture[] getTexture(IGregTechTileEntity b, ForgeDirection side, int mask,
            int color, boolean active, boolean redstone) {
        return new ITexture[]{TextureFactory.of(SubspaceBlocks.STOCK, SubspaceBlocks.Part.CONDUIT.meta)};
    }

    // Drawing and delivery use the same two-face adjacency test. Never ask GT to load a neighbour.
    private static IGregTechTileEntity neighbor(IGregTechTileEntity from, ForgeDirection side) {
        if (from.getCoverAtSide(side).isValid()) return null;
        int x = from.getXCoord() + side.offsetX;
        int y = from.getYCoord() + side.offsetY;
        int z = from.getZCoord() + side.offsetZ;
        World world = from.getWorld();
        if (!world.func_72899_e(x, y, z)) return null;
        TileEntity tile = world.func_147438_o(x, y, z);
        if (!(tile instanceof IGregTechTileEntity) || tile.func_145837_r()) return null;
        IGregTechTileEntity to = (IGregTechTileEntity)tile;
        ForgeDirection face = side.getOpposite();
        if (to.getCoverAtSide(face).isValid()) return null;
        Object machine = to.getMetaTileEntity();
        if (machine instanceof SpatialPipe) return to;
        if (machine instanceof VoidHatch && !(machine instanceof WirelessVoidHatch) && to.getFrontFacing() == face) return to;
        return null;
    }

    @Override public void checkConnections() {
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base == null || !base.isServerSide()) return;
        mCheckConnections = false;
        byte mask = 0;
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            if (neighbor(base, side) != null) mask |= 1 << side.ordinal();
        }
        if (mask != mConnections) {
            mConnections = mask;
            base.issueTextureUpdate();
        }
    }
    @Override public void onFirstTick(IGregTechTileEntity base) {
        super.onFirstTick(base);
        checkConnections();
    }
    @Override public void onPostTick(IGregTechTileEntity base, long tick) {
        if (base.isServerSide() && (mCheckConnections || tick % 20 == 0)) checkConnections();
    }

    /** No cached routes or energy in flight. A changed path is rechecked before each transfer. */
    static int deliver(IGregTechTileEntity source, int offered) {
        if (offered <= 0 || !source.isServerSide()) return 0;
        ArrayDeque<IGregTechTileEntity> queue = new ArrayDeque<>();
        Set<IGregTechTileEntity> visited = new HashSet<>();
        visited.add(source);
        queue.add(source);
        int remaining = offered;
        int pipes = 0;
        while (!queue.isEmpty()) {
            IGregTechTileEntity from = queue.remove();
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                if (from == source && side != source.getFrontFacing()) continue;
                IGregTechTileEntity to = neighbor(from, side);
                if (to == null || !visited.add(to)) continue;
                Object machine = to.getMetaTileEntity();
                if (machine instanceof SpatialPipe) {
                    if (++pipes <= NETWORK_LIMIT) queue.add(to);
                } else if (from != source) {
                    remaining -= ((VoidHatch)machine).receive(remaining);
                    if (remaining == 0) return offered;
                }
            }
        }
        return offered - remaining;
    }
}
