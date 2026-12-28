package com.erul.industry;

import java.util.List;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;

/** Shared architectural stock. Saved damage values are independent of enum ordering. */
public final class SubspaceBlocks {
    private SubspaceBlocks() {}

    private enum Layout {
        SINGLE(0), VERTICAL(5), HORIZONTAL(10), PATH(15), PLANE(255);
        final int bits;
        Layout(int bits) { this.bits = bits; }
    }

    public enum Part {
        CASING(0, "subspace_casing", Layout.PLANE),
        FRAME(1, "reinforced_structural_frame", Layout.PATH),
        ARMOR(2, "heavy_shielding_casing", Layout.PLANE),
        GLASS(0, "subspace_containment_glass", Layout.PLANE),
        COMPOSITE(3, "bloodsteel_composite_casing", Layout.PLANE),
        ACTUATOR(4, "bloodsteel_actuator", Layout.VERTICAL),
        FEEDBACK(5, "bloodsteel_feedback_array", Layout.SINGLE),
        PLATE(6, "subparticle_capture_plate", Layout.VERTICAL),
        COIL(7, "spatial_oscillation_coil", Layout.HORIZONTAL),
        CONSTRAINT(8, "spatial_containment_unit", Layout.SINGLE),
        CONDUIT(9, "void_energy_conduit", Layout.PATH),
        TRACK(10, "particle_acceleration_track", Layout.PATH),
        PRECISION(11, "precision_armor", Layout.PLANE),
        PHASE(12, "phase_matrix", Layout.PATH),
        NERVE(13, "neural_array", Layout.VERTICAL),
        PROJECTOR(14, "field_projector", Layout.SINGLE);

        public final int meta;
        public final String key;
        private final Layout layout;

        Part(int meta, String key, Layout layout) {
            this.meta = meta;
            this.key = key;
            this.layout = layout;
        }

        public Block block() { return this == GLASS ? WINDOW : STOCK; }
        public ItemStack stack() { return new ItemStack(block(), 1, meta); }
    }

    enum Front {
        PULSE, STABILIZER, DISH, REACTOR, SIPHON, MOBIUS, RESONATOR, INDUCER, MAGNET;

        int index(boolean active) { return ordinal() * 2 + (active ? 1 : 0); }
        gregtech.api.interfaces.ITexture texture(boolean active) {
            return gregtech.api.render.TextureFactory.of(STOCK, 272 + index(active));
        }
    }

    public static final Block STOCK = new Stock(Material.field_151573_f);
    public static final Block WINDOW = new Window();
    private static final Part[] SOLIDS = new Part[16];
    static {
        for (Part part : Part.values()) {
            if (part == Part.GLASS) continue;
            if (SOLIDS[part.meta] != null) throw new IllegalStateException("Duplicate subspace metadata");
            SOLIDS[part.meta] = part;
        }
    }

    static void register() {
        GameRegistry.registerBlock(STOCK, StockItem.class, "subspace_casing");
        GameRegistry.registerBlock(WINDOW, StockItem.class, "subspace_containment_glass");
    }

    private static Part part(Block block, int meta) {
        if (block == WINDOW) return Part.GLASS;
        return meta >= 0 && meta < SOLIDS.length && SOLIDS[meta] != null ? SOLIDS[meta] : Part.CASING;
    }

    public static final class StockItem extends ItemBlock {
        public StockItem(Block block) {
            super(block);
            func_77627_a(true);
            func_77656_e(0);
        }
        @Override public int func_77647_b(int damage) { return part(field_150939_a, damage).meta; }
        @Override public String func_77667_c(ItemStack stack) {
            return "tile.erulindustry." + part(field_150939_a, stack.func_77960_j()).key;
        }
    }

    // Right, up in the native RenderBlocks UV basis for down, up, north, south, west, east.
    private static final int[][] UV = {
        {1,0,0, 0,0,-1}, {1,0,0, 0,0,-1}, {-1,0,0, 0,1,0},
        {1,0,0, 0,1,0}, {0,0,1, 0,1,0}, {0,0,-1, 0,1,0}
    };

    private static boolean joins(Part p, IBlockAccess w, int x, int y, int z, ForgeDirection face) {
        Block near=w.func_147439_a(x,y,z);
        if (near != p.block() || w.func_72805_g(x,y,z) != p.meta) {
            if(p!=Part.CASING || near!=gregtech.api.GregTechAPI.sBlockMachines)return false;
            Object te=w.func_147438_o(x,y,z);
            if(!(te instanceof gregtech.api.interfaces.tileentity.IGregTechTileEntity))return false;
            Object m=((gregtech.api.interfaces.tileentity.IGregTechTileEntity)te).getMetaTileEntity();
            if(!(m instanceof PulseTile) && !(m instanceof StabilizerTile) && !(m instanceof SubspacePlant) && !(m instanceof gregtech.api.metatileentity.implementations.MTEHatch &&
                ((gregtech.api.metatileentity.implementations.MTEHatch)m).getCasingTexture()==PulseTile.casing))return false;
        }
        Block front = w.func_147439_a(x+face.offsetX, y+face.offsetY, z+face.offsetZ);
        return !(p==Part.CASING && front==gregtech.api.GregTechAPI.sBlockMachines) && !front.func_149662_c() && !(p == Part.GLASS && front == WINDOW);
    }

    // Low bits: U,R,D,L. High bits: missing inner corners UR,RD,DL,LU.
    static int mask(Part p, IBlockAccess w, int x, int y, int z, int side) {
        int bits = p.layout.bits;
        if (bits == 0 || side < 0 || side >= UV.length) return 0;
        int[] u = UV[side];
        ForgeDirection f = ForgeDirection.getOrientation(side);
        int m = 0;
        if ((bits & 1) != 0 && joins(p,w,x+u[3],y+u[4],z+u[5],f)) m |= 1;
        if ((bits & 2) != 0 && joins(p,w,x+u[0],y+u[1],z+u[2],f)) m |= 2;
        if ((bits & 4) != 0 && joins(p,w,x-u[3],y-u[4],z-u[5],f)) m |= 4;
        if ((bits & 8) != 0 && joins(p,w,x-u[0],y-u[1],z-u[2],f)) m |= 8;
        if (p.layout != Layout.PLANE) return m;
        if ((m&3)==3 && !joins(p,w,x+u[0]+u[3],y+u[1]+u[4],z+u[2]+u[5],f)) m |= 16;
        if ((m&6)==6 && !joins(p,w,x+u[0]-u[3],y+u[1]-u[4],z+u[2]-u[5],f)) m |= 32;
        if ((m&12)==12 && !joins(p,w,x-u[0]-u[3],y-u[1]-u[4],z-u[2]-u[5],f)) m |= 64;
        if ((m&9)==9 && !joins(p,w,x-u[0]+u[3],y-u[1]+u[4],z-u[2]+u[5],f)) m |= 128;
        return m;
    }

    static boolean validPanel(int i){return valid(Layout.PLANE,i);}
    private static boolean valid(Layout layout, int mask) {
        if ((mask & ~layout.bits) != 0) return false;
        return ((mask&16)==0 || (mask&3)==3) && ((mask&32)==0 || (mask&6)==6)
            && ((mask&64)==0 || (mask&12)==12) && ((mask&128)==0 || (mask&9)==9);
    }

    private static class Stock extends Block {
        Stock(Material material) {
            super(material);
            func_149663_c("erulindustry.subspace_casing");
            func_149647_a(Industry.TAB);
            func_149711_c(5);
            func_149752_b(10);
        }

        @Override public int func_149692_a(int meta) { return part(this,meta).meta; }

        @Override @SideOnly(Side.CLIENT)
        public void func_149666_a(Item item, CreativeTabs tab, List list) {
            for (Part p : Part.values()) if (p.block() == this) list.add(p.stack());
        }

        @SideOnly(Side.CLIENT) private IIcon[][] icons;
        @SideOnly(Side.CLIENT) private IIcon[] fronts;
        @Override @SideOnly(Side.CLIENT)
        public void func_149651_a(IIconRegister register) {
            icons = new IIcon[16][];
            if (this == STOCK) {
                fronts = new IIcon[Front.values().length * 2];
                for (Front front : Front.values()) {
                    String name = Industry.ID + ":" + front.name().toLowerCase(java.util.Locale.ROOT) + "_front";
                    fronts[front.index(false)] = register.func_94245_a(name);
                    fronts[front.index(true)] = register.func_94245_a(name + "_active");
                }
            }
            for (Part p : Part.values()) {
                if (p.block() != this) continue;
                IIcon[] row = icons[p.meta] = new IIcon[p.layout.bits+1];
                for (int i=0; i<row.length; i++) {
                    if (valid(p.layout,i)) row[i] = register.func_94245_a(
                        Industry.ID + ":subspace/" + p.key + (i == 0 ? "" : "_" + i));
                }
            }
        }

        @Override @SideOnly(Side.CLIENT)
        public IIcon func_149691_a(int side, int meta) { 
            if (this == STOCK && meta >= 272 && meta < 272 + fronts.length) return fronts[meta-272];
            return meta>=16 && meta<272 && this==STOCK && validPanel(meta-16)?icons[0][meta-16]:icons[part(this,meta).meta][0]; }

        @Override @SideOnly(Side.CLIENT)
        public IIcon func_149673_e(IBlockAccess w, int x, int y, int z, int side) {
            Part p = part(this,w.func_72805_g(x,y,z));
            // A phase backing plate aims a projector away from the mounting face.
            if (p == Part.PROJECTOR) {
                for (ForgeDirection d : ForgeDirection.VALID_DIRECTIONS) {
                    int u=x+d.offsetX, v=y+d.offsetY, q=z+d.offsetZ;
                    if (w.func_147439_a(u,v,q) == STOCK && w.func_72805_g(u,v,q) == Part.PHASE.meta) {
                        if (side != d.getOpposite().ordinal()) return icons[Part.PRECISION.meta][0];
                        break;
                    }
                }
            }
            return icons[p.meta][mask(p,w,x,y,z,side)];
        }
    }

    private static final class Window extends Stock {
        Window() {
            super(Material.field_151592_s);
            func_149663_c("erulindustry.subspace_containment_glass");
            func_149713_g(0);
            field_149762_H = Block.field_149778_k;
        }
        @Override public boolean func_149662_c() { return false; }
        @Override public boolean func_149686_d() { return false; }
        @Override @SideOnly(Side.CLIENT) public int func_149701_w() { return 1; }
        @Override @SideOnly(Side.CLIENT)
        public boolean func_149646_a(IBlockAccess w, int x, int y, int z, int face) {
            return w.func_147439_a(x,y,z) != this && super.func_149646_a(w,x,y,z,face);
        }
    }
}
