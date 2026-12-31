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

/** Dedicated architecture. Registry, damage and translation keys stay independent of enum order. */
public final class FactoryBlocks {
    private FactoryBlocks() {}

    enum Part implements PanelEdges.Surface {
        PORCELAIN('0', 0, 0, "porcelain", 255),
        GIRDER('1', 0, 1, "girder", 15),
        SATIN('2', 0, 2, "satin", 255),
        DECK('3', 0, 3, "deck", 255),
        SOCKET('S', 0, 4, "socket", 255),
        LINER('4', 0, 5, "liner", 0),
        FLANGE('5', 0, 6, "flange", 0),
        REFRACTORY('6', 0, 7, "refractory", 255),
        CRYO('7', 0, 8, "cryo", 15),
        HOT('8', 0, 9, "hot", 15),
        INDEX('9', 0, 10, "index", 15),
        LOUVER('j', 0, 11, "louver", 0),
        RAIL('k', 0, 12, "rail", 15),
        COPPER('o', 0, 13, "copper", 15),
        YOKE('q', 0, 14, "yoke", 0),
        CRANE('x', 0, 15, "crane", 15),
        ENAMEL('y', 1, 0, "enamel", 15),
        LENS('z', 1, 1, "lens", 0),
        BASALT('U', 1, 2, "basalt", 255),
        IVORY('A', 1, 3, "ivory", 255),
        ORRERY('W', 1, 4, "orrery", 15),
        SACRISTY('b', 1, 5, "sacristy", 255),
        LUMEN('e', 1, 6, "lumen", 0),
        SIGIL('u', 1, 7, "sigil", 0),
        INDUCTOR('I', 1, 8, "inductor", 0),
        BUS('V', 1, 9, "bus", 0),
        PHASE('M', 1, 10, "phase", 0),
        DRIVE('J', 1, 11, "drive", 0),
        FOCUS('l', 1, 12, "focus", 0),
        LOGIC('n', 1, 13, "logic", 0),
        VISION('g', 2, 0, "vision", 255),
        AMETHYST('d', 2, 1, "amethyst", 255),
        TURQUOISE('G', 2, 2, "turquoise", 255);

        final char symbol;
        final int group, meta, bits;
        final String key;

        Part(char symbol, int group, int meta, String key, int bits) {
            this.symbol = symbol;
            this.group = group;
            this.meta = meta;
            this.key = key;
            this.bits = bits;
        }

        Block block() { return STOCK[group]; }
        ItemStack stack(int n) { return new ItemStack(block(),n,meta); }
        boolean socket() { return this == SOCKET || this == SACRISTY; }

        @Override public boolean joins(IBlockAccess w, int x, int y, int z, ForgeDirection f) {
            Block near = w.func_147439_a(x,y,z);
            if ((near != block() || w.func_72805_g(x,y,z) != meta)
                && (!socket() || !PanelEdges.port(w,x,y,z,near,this))) return false;
            return PanelEdges.exposed(w,x,y,z,f,socket(),group == 2 ? block() : null);
        }

        int mask(IBlockAccess w, int x, int y, int z, int face) {
            return PanelEdges.mask(this,bits,w,x,y,z,face);
        }
    }

    private static final String[] NAMES = {"factory_plate","factory_fitting","factory_glass"};
    private static final Stock[] STOCK = {new Stock(0),new Stock(1),new Window()};
    private static final Part[][] TYPES = new Part[3][16];
    static {
        for (Part p : Part.values()) {
            if (TYPES[p.group][p.meta] != null) throw new IllegalStateException("Duplicate architecture " + p);
            TYPES[p.group][p.meta] = p;
        }
    }

    static void register() {
        for (Stock b : STOCK) GameRegistry.registerBlock(b, StockItem.class, NAMES[b.group]);
    }

    static void recipes() { FactoryRecipes.register(); }

    static Part panel(MegaLayout.Kind kind) {
        return kind == MegaLayout.Kind.MAGIC ? Part.SACRISTY : Part.SOCKET;
    }

    // The rear plate is mandatory directly behind every socket and the controller, including
    // side galleries. No per-hatch persistent texture IDs or orientation-specific NBT.
    static Part backing(IBlockAccess w, int x, int y, int z) {
        // The 0.28 controller has a logic station instead of an ordinary backplane.
        // Do not let unrelated adjacent logic blocks repaint legacy or subspace hatches.
        if (w.func_147439_a(x,y,z) == gregtech.api.GregTechAPI.sBlockMachines) {
            Object tile=w.func_147438_o(x,y,z);
            if (tile instanceof gregtech.api.interfaces.tileentity.IGregTechTileEntity) {
                gregtech.api.interfaces.tileentity.IGregTechTileEntity gt =
                    (gregtech.api.interfaces.tileentity.IGregTechTileEntity)tile;
                if (gt.getMetaTileEntity() instanceof MegaIndustry) {
                    ForgeDirection rear=gt.getFrontFacing().getOpposite();
                    int a=x+rear.offsetX, c=z+rear.offsetZ;
                    if (w.func_147439_a(a,y,c)==Part.LOGIC.block() && w.func_72805_g(a,y,c)==Part.LOGIC.meta)
                        return panel(((MegaIndustry)gt.getMetaTileEntity()).kind);
                }
            }
        }
        for (ForgeDirection f : ForgeDirection.VALID_DIRECTIONS) {
            int a=x+f.offsetX, b=y+f.offsetY, c=z+f.offsetZ;
            Block near=w.func_147439_a(a,b,c);
            if (near == STOCK[0] && w.func_72805_g(a,b,c) == Part.LINER.meta) return Part.SOCKET;
            if (near == STOCK[1] && w.func_72805_g(a,b,c) == Part.SIGIL.meta) return Part.SACRISTY;
        }
        return null;
    }

    public static final class StockItem extends ItemBlock {
        public StockItem(Block b) {
            super(b);
            func_77627_a(true);
            func_77656_e(0);
        }
        @Override public int func_77647_b(int meta) { return ((Stock)field_150939_a).part(meta).meta; }
        @Override public String func_77667_c(ItemStack stack) {
            return "tile.erulindustry.factory_" + ((Stock)field_150939_a).part(stack.func_77960_j()).key;
        }
    }

    private static class Stock extends Block {
        final int group;
        @SideOnly(Side.CLIENT) private IIcon[][] icons;

        Stock(int group) {
            super(group == 2 ? Material.field_151592_s : Material.field_151573_f);
            this.group = group;
            func_149663_c(Industry.ID + "." + NAMES[group]);
            func_149647_a(Industry.TAB);
            func_149711_c(5);
            func_149752_b(10);
        }

        Part part(int meta) {
            Part[] row=TYPES[group];
            return meta>=0 && meta<row.length && row[meta]!=null ? row[meta] : row[0];
        }

        @Override public int func_149692_a(int meta) { return part(meta).meta; }
        @Override @SideOnly(Side.CLIENT)
        public void func_149666_a(Item item, CreativeTabs tab, List list) {
            for (Part p : TYPES[group]) if (p != null) list.add(p.stack(1));
        }

        @Override @SideOnly(Side.CLIENT)
        public void func_149651_a(IIconRegister reg) {
            icons = new IIcon[16][];
            for (Part p : TYPES[group]) {
                if (p == null) continue;
                IIcon[] row = icons[p.meta] = new IIcon[p.bits+1];
                for (int m=0; m<=p.bits; m++) if (SubspaceBlocks.validPanel(m))
                    row[m]=reg.func_94245_a(Industry.ID + ":factory/" + p.key + (m == 0 ? "" : "_" + m));
            }
        }

        @Override @SideOnly(Side.CLIENT)
        public IIcon func_149691_a(int side, int meta) {
            // As in PulseSkin, the high range is a renderer lookup only, never block damage.
            if (group != 2 && meta>=16 && meta<272 && SubspaceBlocks.validPanel(meta-16))
                return icons[(group==0 ? Part.SOCKET : Part.SACRISTY).meta][meta-16];
            return icons[part(meta).meta][0];
        }

        @Override @SideOnly(Side.CLIENT)
        public IIcon func_149673_e(IBlockAccess w,int x,int y,int z,int side) {
            Part p = part(w.func_72805_g(x,y,z));
            return icons[p.meta][p.mask(w,x,y,z,side)];
        }
    }

    private static final class Window extends Stock {
        Window() {
            super(2);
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
