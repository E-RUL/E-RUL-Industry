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
        private final ITexture[] faces=new ITexture[256];
        PulseSkin(){
            for(int mask=0;mask<faces.length;mask++)if(SubspaceBlocks.validPanel(mask))faces[mask]=TextureFactory.of(SubspaceBlocks.STOCK,16+mask);
        }
        @Override public boolean isValidTexture(){return true;}
        @SideOnly(Side.CLIENT) private ITexture at(ISBRContext c,int face){
            if(!(c instanceof ISBRWorldContext))return faces[0];
            IBlockAccess world=((ISBRWorldContext)c).getBlockAccess();
            return faces[world==null?0:SubspaceBlocks.mask(SubspaceBlocks.Part.CASING,world,c.getX(),c.getY(),c.getZ(),face)];
        }
        @Override @SideOnly(Side.CLIENT) public void renderYNeg(ISBRContext c){at(c,0).renderYNeg(c);}
        @Override @SideOnly(Side.CLIENT) public void renderYPos(ISBRContext c){at(c,1).renderYPos(c);}
        @Override @SideOnly(Side.CLIENT) public void renderZNeg(ISBRContext c){at(c,2).renderZNeg(c);}
        @Override @SideOnly(Side.CLIENT) public void renderZPos(ISBRContext c){at(c,3).renderZPos(c);}
        @Override @SideOnly(Side.CLIENT) public void renderXNeg(ISBRContext c){at(c,4).renderXNeg(c);}
        @Override @SideOnly(Side.CLIENT) public void renderXPos(ISBRContext c){at(c,5).renderXPos(c);}
    }

    
