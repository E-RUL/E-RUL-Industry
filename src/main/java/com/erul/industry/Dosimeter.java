package com.erul.industry;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;

final class Dosimeter extends Item {
    static final String[] LEVEL={"正常","微量","轻度","中度","重度","严重","极端"};
    static final int[] THRESHOLD={0,1,5000,25000,100000,500000,2000000};
    static int level(long n) {
        int level=0;
        while (level+1<THRESHOLD.length && n>=THRESHOLD[level+1]) level++;
        return level;
    }
    Dosimeter() {
        func_77655_b("erulindustry.dosimeter");
        func_111206_d("erulindustry:dosimeter");
        func_77637_a(Industry.TAB);
        func_77625_d(1);
    }
    @Override @SideOnly(Side.CLIENT) @SuppressWarnings({"unchecked","rawtypes"})
    public void func_77624_a(ItemStack stack,EntityPlayer p,List lines,boolean advanced) {
        lines.add(net.minecraft.util.StatCollector.func_74838_a("item.erulindustry.dosimeter.tip"));
        lines.add("§7右键 · 区块存量与趋势   潜行右键 · 9×9 热图");
    }
    @Override public ItemStack func_77659_a(ItemStack stack,World w,EntityPlayer p) {
        if (w.field_72995_K || !(p instanceof EntityPlayerMP)) return stack;
        int x=(int)Math.floor(p.field_70165_t)>>4,z=(int)Math.floor(p.field_70161_v)>>4;
        int dim=w.field_73011_w.field_76574_g;
        FreeYazi stock=FreeYazi.get(w);
        long amount=stock.amount(x,z);
        NBTTagCompound n=stack.func_77978_p();
        if (n==null) { n=new NBTTagCompound(); stack.func_77982_d(n); }
        String trend="待测";
        if (n.func_74764_b("points") && n.func_74762_e("dim")==dim && n.func_74762_e("cx")==x && n.func_74762_e("cz")==z) {
            long old=n.func_74763_f("points");
            trend=amount>old?"上升 +"+(amount-old):amount<old?"下降 "+(amount-old):"平稳";
        }
        n.func_74768_a("dim",dim); n.func_74768_a("cx",x); n.func_74768_a("cz",z); n.func_74772_a("points",amount);
        if (p.func_70093_af()) YaziSignal.map((EntityPlayerMP)p,stock,x,z);
        else p.func_145747_a(new ChatComponentText("§d自由亚子 §7区块 ["+x+", "+z+"] §f"+amount+" 点 · "+LEVEL[level(amount)]+" · "+trend));
        return stack;
    }
}
