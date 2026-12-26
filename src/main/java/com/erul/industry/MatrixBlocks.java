package com.erul.industry;

import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.render.TextureFactory;
import gregtech.api.render.ISBRContext;
import gregtech.api.render.ISBRWorldContext;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

public final class MatrixBlocks {
    public static final Block FRAME=new Frame();
    public static final int ID=31891;
    public static ItemStack CONTROLLER;
    static int textureId;
    static ITexture casing;
    static void register(){GameRegistry.registerBlock(FRAME,"matrix_frame");}
    static void registerMachine(){
        if(gregtech.api.GregTechAPI.METATILEENTITIES[ID]!=null)
            throw new IllegalStateException("Matrix MTE ID in use: "+ID);
        CONTROLLER=new MatrixTile(ID).getStackForm(1);
    }
    static void registerTexture() {
        ITexture[][] pages=Textures.BlockIcons.casingTexturePages;
        for(int page=pages.length-1;page>0;page--){
            if(pages[page]!=null)continue;
            pages[page]=new ITexture[128];
            textureId=(page<<7)|1;
            casing=new ConnectedCasing();
            Textures.BlockIcons.setCasingTextureForId(textureId,casing);
            return;
        }
        throw new IllegalStateException("No free GT casing texture page");
    }

    static ITexture[] controller(net.minecraftforge.common.util.ForgeDirection side,net.minecraftforge.common.util.ForgeDirection face,int front){
        if(side!=face && side!=net.minecraftforge.common.util.ForgeDirection.UP)return new ITexture[]{casing};
        return new ITexture[]{casing,TextureFactory.of(FRAME,side==face?front:2)};
    }

    // GT keeps the hatch overlay. Only the underlying casing depends on the four neighbours.
    private static final class ConnectedCasing implements ITexture {
        private final ITexture[] faces=new ITexture[16];
        ConnectedCasing(){
            for(int mask=0;mask<faces.length;mask++)faces[mask]=TextureFactory.of(FRAME,16+mask);
        }
        @Override public boolean isValidTexture(){return true;}
        @SideOnly(Side.CLIENT) private ITexture at(ISBRContext c,int face){
            if(!(c instanceof ISBRWorldContext))return faces[0];
            IBlockAccess world=((ISBRWorldContext)c).getBlockAccess();
            return faces[world==null?0:Frame.mask(world,c.getX(),c.getY(),c.getZ(),face)];
        }
        @Override @SideOnly(Side.CLIENT) public void renderYNeg(ISBRContext c){at(c,0).renderYNeg(c);}
        @Override @SideOnly(Side.CLIENT) public void renderYPos(ISBRContext c){at(c,1).renderYPos(c);}
        @Override @SideOnly(Side.CLIENT) public void renderZNeg(ISBRContext c){at(c,2).renderZNeg(c);}
        @Override @SideOnly(Side.CLIENT) public void renderZPos(ISBRContext c){at(c,3).renderZPos(c);}
        @Override @SideOnly(Side.CLIENT) public void renderXNeg(ISBRContext c){at(c,4).renderXNeg(c);}
        @Override @SideOnly(Side.CLIENT) public void renderXPos(ISBRContext c){at(c,5).renderXPos(c);}
    }

    private static final class Frame extends Block {
        @SideOnly(Side.CLIENT) private IIcon[] connected;
        // Rows are the right and up vectors in the default RenderBlocks UV orientation.
        private static final int[][] UV = {{1,0,0,0,0,-1},{1,0,0,0,0,-1},
            {-1,0,0,0,1,0},{1,0,0,0,1,0},{0,0,1,0,1,0},{0,0,-1,0,1,0}};
        @Override @SideOnly(Side.CLIENT) public void func_149651_a(IIconRegister register) {
            connected=new IIcon[16];
            for (int i=0;i<16;i++)
                connected[i]=register.func_94245_a("erulindustry:matrix_frame"+(i==0?"":"_"+i));
            field_149761_L=connected[0];
            grow=register.func_94245_a("erulindustry:growth_front");
            branch=register.func_94245_a("erulindustry:branch_front");
            eden=register.func_94245_a("erulindustry:eden_front");
            front=register.func_94245_a("erulindustry:matrix_front");
            top=register.func_94245_a("erulindustry:matrix_top");
        }
        @Override @SideOnly(Side.CLIENT) public IIcon func_149673_e(IBlockAccess world,int x,int y,int z,int face) {
            return connected[mask(world,x,y,z,face)];
        }
        @SideOnly(Side.CLIENT) static boolean joins(IBlockAccess world,int x,int y,int z,int face){
            // Close the rail where a step or a column hides the next face.
            net.minecraftforge.common.util.ForgeDirection f=net.minecraftforge.common.util.ForgeDirection.getOrientation(face);
            Block cover=world.func_147439_a(x+f.offsetX,y+f.offsetY,z+f.offsetZ);
            // GT full blocks advertise a non-opaque material for their overlays.
            if(cover.func_149662_c() || cover==gregtech.api.GregTechAPI.sBlockMachines)return false;
            Block block=world.func_147439_a(x,y,z);
            if(block==FRAME)return true;
            if(block!=gregtech.api.GregTechAPI.sBlockMachines)return false;
            Object tile=world.func_147438_o(x,y,z);
            if(!(tile instanceof IGregTechTileEntity))return false;
            IGregTechTileEntity gt=(IGregTechTileEntity)tile;
            Object m=gt.getMetaTileEntity();
            if(m instanceof MatrixTile || m instanceof EdenTile || m instanceof EdenModule)return true;
            return m instanceof MTEHatch && ((MTEHatch)m).getCasingTexture()==casing;
        }
        @SideOnly(Side.CLIENT) static int mask(IBlockAccess world,int x,int y,int z,int face){
            if(face<0 || face>=UV.length)return 0;
            int[] u=UV[face];
            int mask=0;
            if(joins(world,x+u[3],y+u[4],z+u[5],face))mask|=1;
            if(joins(world,x+u[0],y+u[1],z+u[2],face))mask|=2;
            if(joins(world,x-u[3],y-u[4],z-u[5],face))mask|=4;
            if(joins(world,x-u[0],y-u[1],z-u[2],face))mask|=8;
            return mask;
        }
        @SideOnly(Side.CLIENT) private IIcon front,top,eden,grow,branch;
        @Override @SideOnly(Side.CLIENT) public IIcon func_149691_a(int face,int meta){
            return meta==4?grow:meta==5?branch:meta==3?eden:meta==1?front:meta==2?top:connected[meta>=16 && meta<32?meta-16:0];
        }
        Frame() {
            super(Material.field_151573_f);
            func_149663_c("erulindustry.matrix_frame");
            func_149658_d("erulindustry:matrix_frame");
            func_149647_a(Industry.TAB);
            func_149711_c(5); func_149752_b(10);
        }
    }

}
