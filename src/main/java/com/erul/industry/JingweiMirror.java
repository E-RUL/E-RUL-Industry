package com.erul.industry;

import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

public final class JingweiMirror extends JingweiHatch {
    private static final String LINK = "ErulJingweiLink";
    private NBTTagCompound link;
    private Jingwei connected;

    JingweiMirror(int id) { super(id, "jingwei_mirror", "ME 超集成样板总成镜像"); }
    private JingweiMirror(String name, String[] description, ITexture[][][] textures) {
        super(name, description, textures);
    }
    @Override public JingweiMirror newMetaEntity(IGregTechTileEntity base) {
        return new JingweiMirror(mName, mDescriptionArray, mTextures);
    }
    static boolean stick(ItemStack held) {
        return held != null && ItemList.Tool_DataStick.isStackEqual(held, false, true);
    }
    static void write(Jingwei ledger, ItemStack stick) {
        IGregTechTileEntity base = ledger.getBaseMetaTileEntity();
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74778_a("Id", ledger.identity);
        tag.func_74768_a("Dim", base.getWorld().field_73011_w.field_76574_g);
        tag.func_74768_a("X", base.getXCoord());
        tag.func_74768_a("Y", base.getYCoord());
        tag.func_74768_a("Z", base.getZCoord());
        if (stick.func_77978_p() == null) stick.func_77982_d(new NBTTagCompound());
        stick.func_77978_p().func_74782_a(LINK, tag);
    }
    private static Jingwei resolve(NBTTagCompound target) {
        if (target == null || !target.func_74764_b("Id")) return null;
        World world = DimensionManager.getWorld(target.func_74762_e("Dim"));
        int x = target.func_74762_e("X"), y = target.func_74762_e("Y"), z = target.func_74762_e("Z");
        if (world == null || !world.func_72899_e(x, y, z)) return null;
        TileEntity tile = world.func_147438_o(x, y, z);
        if (!(tile instanceof IGregTechTileEntity)) return null;
        Object machine = ((IGregTechTileEntity) tile).getMetaTileEntity();
        if (!(machine instanceof Jingwei)) return null;
        Jingwei master = (Jingwei) machine;
        return master.live() && master.identity.equals(target.func_74779_i("Id")) ? master : null;
    }
    private void detach() {
        Jingwei previous = connected;
        connected = null;
        previous.mirrors.remove(this);
        previous.network.disconnect(this);
    }
    @Override Jingwei master() {
        Jingwei target = live() ? resolve(link) : null;
        if (target != connected) {
            if (connected != null) detach();
            connected = target;
            if (target != null) target.mirrors.add(this);
        }
        return target;
    }
    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (base.isClientSide()) return true;
        ItemStack held = player.func_70694_bm();
        if (stick(held) && owner(player)) {
            NBTTagCompound tag = held.func_77978_p();
            NBTTagCompound target = tag == null ? null : tag.func_74775_l(LINK);
            Jingwei warehouse = resolve(target);
            if (player.func_70093_af()) link = null;
            else if (warehouse != null && warehouse.owner(player) && warehouse.permits(player)) {
                link = (NBTTagCompound) target.func_74737_b();
            } else {
                player.func_145747_a(new ChatComponentTranslation("erulindustry.jingwei.no_link"));
                return true;
            }
            master();
            func_70296_d();
            wake();
            player.func_145747_a(new ChatComponentTranslation(link == null
                ? "erulindustry.jingwei.unlinked" : "erulindustry.jingwei.linked"));
            return true;
        }
        if (master() == null) {
            player.func_145747_a(new ChatComponentTranslation("erulindustry.jingwei.no_link"));
            return true;
        }
        return super.onRightclick(base, player);
    }
    @Override public void onPostTick(IGregTechTileEntity base, long tick) {
        if (base.isServerSide() && tick % 20 == 0) {
            Jingwei warehouse = master();
            base.setActive(warehouse != null && warehouse.operational());
        }
    }
    @Override public void onRemoval() {
        if (connected != null) detach();
        connected = null;
        super.onRemoval();
    }
    @Override public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        if (link != null) tag.func_74782_a(LINK, link.func_74737_b());
    }
    @Override public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        if (link != null) tag.func_74782_a(LINK, link.func_74737_b());
    }
    @Override public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        link = tag.func_74764_b(LINK) ? tag.func_74775_l(LINK) : null;
    }
}
