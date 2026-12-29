package com.erul.industry;

import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;

/** Wired endpoint. SpatialPipe delivers only to the front and subtracts exactly the accepted quantity. */
public final class MagicPsiHatch extends VoidHatch implements MagicLedger.Account {
    MagicPsiHatch() {
        super(31925, false, 11, "erulindustry.magic_psi", "虚能汇入仓",
            new String[]{"灵枢 · 正面接空间管道 · 右击查看缓存", "储量 2,400 Ψ · 可并联",
                "天枢能耗 V 后可开启虚能替代，不替代实物和许可"});
    }
    private MagicPsiHatch(String name, String[] desc, ITexture[][][] textures) {
        super(name, desc, textures, false, 11);
    }
    @Override public MagicPsiHatch newMetaEntity(IGregTechTileEntity base) {
        return new MagicPsiHatch(mName, mDescriptionArray, mTextures);
    }
    @Override boolean operational() {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        return isValid() && b.isServerSide() && b.isAllowedToWork() && VoidEndpoint.installed(b);
    }
    @Override public int balance() { return stored; }
    @Override public boolean take(int amount) {
        if (amount <= 0 || amount > stored || !operational()) return false;
        change(-amount);
        return true;
    }
    @Override public void refund(int amount) { change(amount); }
    @Override public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        if (stored > 0) tag.func_74768_a("voidStock", stored);
    }
    @Override public boolean onRightclick(IGregTechTileEntity b, EntityPlayer player) {
        if (b.isServerSide()) player.func_145747_a(new ChatComponentText("虚能汇入仓 · " + stored + " / " + capacity() + " Ψ"));
        return true;
    }
}
