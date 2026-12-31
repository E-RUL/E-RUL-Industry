package com.erul.industry;

import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaPipeEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import net.minecraft.block.Block;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;

/** One UV convention and one occlusion test for both sides of a casing/hatch seam. */
final class PanelEdges {
    interface Surface {
        boolean joins(IBlockAccess w, int x, int y, int z, ForgeDirection f);
    }

    static boolean port(IBlockAccess w, int x, int y, int z, Block near, FactoryBlocks.Part skin) {
        if (near != GregTechAPI.sBlockMachines) {
            if (skin == FactoryBlocks.Part.SOCKET || !OutputSkin.connected(x,y,z)
                || !EssentiaWorks.mess(w.func_147438_o(x,y,z))) return false;
        } else {
            Object te = w.func_147438_o(x,y,z);
            if (!(te instanceof IGregTechTileEntity)) return false;
            Object m = ((IGregTechTileEntity)te).getMetaTileEntity();
            if (m instanceof PulseTile || m instanceof StabilizerTile || m instanceof SubspacePlant) return skin == null;
            if (!(m instanceof MegaIndustry) && !(m instanceof MTEHatch
                && ((MTEHatch)m).getCasingTexture() == PulseTile.casing)) return false;
        }
        return FactoryBlocks.backing(w,x,y,z) == skin;
    }

    static boolean exposed(IBlockAccess w, int x, int y, int z, ForgeDirection face, boolean port, Block glass) {
        x += face.offsetX;
        y += face.offsetY;
        z += face.offsetZ;
        Block front = w.func_147439_a(x,y,z);
        // GT machines and pipes share a block ID. Check the actual tile before the block's
        // opacity flag. Both ends can carry a plate facing the viewer or the hatch.
        if (port && front == GregTechAPI.sBlockMachines) {
            Object te = w.func_147438_o(x,y,z);
            if (!(te instanceof IGregTechTileEntity)) return false;
            IGregTechTileEntity gt = (IGregTechTileEntity)te;
            Object m = gt.getMetaTileEntity();
            return m instanceof MetaPipeEntity && ((MetaPipeEntity)m).getCollisionThickness() < 1
                && !gt.getCoverAtSide(face.getOpposite()).isValid() && !gt.getCoverAtSide(face).isValid();
        }
        return front != glass && !front.func_149662_c();
    }

    // Right, up in the native RenderBlocks UV basis for down, up, north, south, west, east.
    private static final int[][] UV = {
        {1,0,0, 0,0,-1}, {1,0,0, 0,0,-1}, {-1,0,0, 0,1,0},
        {1,0,0, 0,1,0}, {0,0,1, 0,1,0}, {0,0,-1, 0,1,0}
    };

    // Low bits: U,R,D,L. High bits: missing inner corners UR,RD,DL,LU.
    static int mask(Surface p, int bits, IBlockAccess w, int x, int y, int z, int side) {
        if (bits == 0 || side < 0 || side >= UV.length) return 0;
        int[] u = UV[side];
        ForgeDirection f = ForgeDirection.getOrientation(side);
        int m = 0;
        if ((bits & 1) != 0 && p.joins(w,x+u[3],y+u[4],z+u[5],f)) m |= 1;
        if ((bits & 2) != 0 && p.joins(w,x+u[0],y+u[1],z+u[2],f)) m |= 2;
        if ((bits & 4) != 0 && p.joins(w,x-u[3],y-u[4],z-u[5],f)) m |= 4;
        if ((bits & 8) != 0 && p.joins(w,x-u[0],y-u[1],z-u[2],f)) m |= 8;
        if (bits != 255) return m;
        if ((m&3)==3 && !p.joins(w,x+u[0]+u[3],y+u[1]+u[4],z+u[2]+u[5],f)) m |= 16;
        if ((m&6)==6 && !p.joins(w,x+u[0]-u[3],y+u[1]-u[4],z+u[2]-u[5],f)) m |= 32;
        if ((m&12)==12 && !p.joins(w,x-u[0]-u[3],y-u[1]-u[4],z-u[2]-u[5],f)) m |= 64;
        if ((m&9)==9 && !p.joins(w,x-u[0]+u[3],y-u[1]+u[4],z-u[2]+u[5],f)) m |= 128;
        return m;
    }
}
