package com.erul.industry;

import gregtech.api.interfaces.ITexture;
import gregtech.api.render.TextureFactory;
import gregtech.api.render.ISBRContext;
import gregtech.api.render.ISBRWorldContext;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.world.IBlockAccess;

final class PulseSkin implements ITexture {
    private final ITexture[] faces = panels(SubspaceBlocks.STOCK);
    private final ITexture[] steel = panels(FactoryBlocks.Part.SOCKET.block());
    private final ITexture[] astral = panels(FactoryBlocks.Part.SACRISTY.block());

    private static ITexture[] panels(Block block) {
        ITexture[] row = new ITexture[256];
        for(int i=0;i<row.length;i++) if(SubspaceBlocks.validPanel(i)) row[i]=TextureFactory.of(block,16+i);
        return row;
    }

    @Override public boolean isValidTexture() { return true; }

    @SideOnly(Side.CLIENT) private ITexture at(ISBRContext c,int face) {
        if (!(c instanceof ISBRWorldContext)) return faces[0];
        IBlockAccess world=((ISBRWorldContext)c).getBlockAccess();
        if (world == null) return faces[0];
        int x=c.getX(), y=c.getY(), z=c.getZ();
        FactoryBlocks.Part skin=FactoryBlocks.backing(world,x,y,z);
        if (skin == null) return faces[SubspaceBlocks.mask(SubspaceBlocks.Part.CASING,world,x,y,z,face)];
        return (skin == FactoryBlocks.Part.SOCKET ? steel : astral)[skin.mask(world,x,y,z,face)];
    }
    @Override @SideOnly(Side.CLIENT) public void renderYNeg(ISBRContext c){at(c,0).renderYNeg(c);}
    @Override @SideOnly(Side.CLIENT) public void renderYPos(ISBRContext c){at(c,1).renderYPos(c);}
    @Override @SideOnly(Side.CLIENT) public void renderZNeg(ISBRContext c){at(c,2).renderZNeg(c);}
    @Override @SideOnly(Side.CLIENT) public void renderZPos(ISBRContext c){at(c,3).renderZPos(c);}
    @Override @SideOnly(Side.CLIENT) public void renderXNeg(ISBRContext c){at(c,4).renderXNeg(c);}
    @Override @SideOnly(Side.CLIENT) public void renderXPos(ISBRContext c){at(c,5).renderXPos(c);}
}

    
