package com.erul.industry;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.render.TextureFactory;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

public final class MagnetBlocks extends Block {
    static final MagnetBlocks BLOCK = new MagnetBlocks("magnet", 12);
    static final MagnetBlocks RECOVERY = new MagnetBlocks("recovery", 5);
    private final String key;
    private final int count;
    static int skin;
    static ITexture casing;
    private IIcon[] icons;

    private MagnetBlocks(String key, int count) {
        super(Material.field_151573_f);
        this.key = key;
        this.count = count;
        func_149663_c("erulindustry." + key);
        func_149647_a(Industry.TAB);
        func_149711_c(5);
        func_149752_b(10);
    }
    static void register() {
        GameRegistry.registerBlock(BLOCK, Part.class, BLOCK.key);
        GameRegistry.registerBlock(RECOVERY, Part.class, RECOVERY.key);
    }
    static ItemStack recovery(int meta) { return new ItemStack(RECOVERY, 1, meta); }
    static void texture() {
        skin = MatrixBlocks.textureId + 2;
        casing = TextureFactory.of(BLOCK, 0);
        Textures.BlockIcons.setCasingTextureForId(skin, casing);
    }
    static ItemStack part(int meta, int count) { return new ItemStack(BLOCK, count, meta); }
    @Override public int func_149692_a(int meta) { return meta; }
    @Override @SideOnly(Side.CLIENT)
    public void func_149666_a(Item item, CreativeTabs tab, List list) {
        for (int i = 0; i < count; i++) list.add(new ItemStack(this, 1, i));
    }
    @Override @SideOnly(Side.CLIENT)
    public void func_149651_a(IIconRegister registry) {
        icons = new IIcon[count];
        for (int i = 0; i < count; i++) icons[i] = registry.func_94245_a("erulindustry:" + key + "_" + i);
    }
    @Override @SideOnly(Side.CLIENT)
    public IIcon func_149691_a(int side, int meta) { return icons[meta >= 0 && meta < count ? meta : 0]; }

    public static final class Part extends ItemBlock {
        public Part(Block block) {
            super(block);
            func_77627_a(true);
            func_77656_e(0);
        }
        @Override public int func_77647_b(int damage) { return damage; }
        @Override public String func_77667_c(ItemStack stack) {
            return "tile.erulindustry." + ((MagnetBlocks)field_150939_a).key + "_" + stack.func_77960_j();
        }
    }
}
