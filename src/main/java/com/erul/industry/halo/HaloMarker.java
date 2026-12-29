package com.erul.industry.halo;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.util.GTUtility;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

/** Local selector for packs without TT. Always register so adding TT preserves existing plates. */
public final class HaloMarker extends Item {
    public static final String ID = "jingwei_catalyst_marker";
    public static final String KEY = "erulJingweiCatalystMarker";
    static HaloMarker local;

    static void register() {
        local = new HaloMarker();
        GameRegistry.registerItem(local, ID);
    }

    private HaloMarker() {
        func_77655_b("erulindustry." + ID);
        func_111206_d("minecraft:paper");
        func_77625_d(1);
    }

    @SideOnly(Side.CLIENT)
    public static void hideBlank() { codechicken.nei.api.API.hideItem(new ItemStack(local)); }

    static ItemStack encode(Item item, ItemStack sample) {
        if (!(item instanceof HaloMarker)) {
            if (cpw.mods.fml.common.Loader.isModLoaded("tenkeitech")) return Tenkei.encode(item, sample);
            return null;
        }
        NBTTagCompound data = new NBTTagCompound();
        data.func_74768_a("schemaVersion", 1);
        data.func_74782_a("catalyst", GTUtility.saveItem(sample));
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74782_a(KEY, data);
        ItemStack result = new ItemStack(item);
        result.func_77982_d(tag);
        return result;
    }

    public static ItemStack decode(ItemStack marker) {
        if (marker == null) return null;
        if (marker.func_77973_b() instanceof HaloMarker) return sample(marker);
        return cpw.mods.fml.common.Loader.isModLoaded("tenkeitech") ? Tenkei.decode(marker) : null;
    }

    private static final class Tenkei {
        static ItemStack encode(Item item, ItemStack sample) {
            try { return ((com.tenkeitech.item.ItemPatternCatalystMarker)item).createMarker(sample); }
            catch (IllegalArgumentException | ClassCastException invalid) { return null; }
        }
        static ItemStack decode(ItemStack marker) {
            return com.tenkeitech.item.ItemPatternCatalystMarker.getCatalyst(marker);
        }
    }

    private static ItemStack sample(ItemStack marker) {
        if (marker == null || !marker.func_77942_o()) return null;
        NBTTagCompound data = marker.func_77978_p().func_74775_l(KEY);
        if (data.func_74762_e("schemaVersion") != 1) return null;
        ItemStack stack = GTUtility.loadItem(data.func_74775_l("catalyst"));
        if (stack == null || stack.func_77973_b() == null || stack.func_77973_b() instanceof HaloMarker
                || "tenkeitech:pattern_catalyst_marker".equals(Item.field_150901_e.func_148750_c(stack.func_77973_b()))) return null;
        return stack;
    }

    @Override public String func_77653_i(ItemStack item) {
        ItemStack stack = sample(item);
        return stack == null ? super.func_77653_i(item)
            : StatCollector.func_74837_a("erulindustry.jingwei.marker.for", stack.func_82833_r());
    }

    @Override @SideOnly(Side.CLIENT)
    @SuppressWarnings({"rawtypes","unchecked"})
    public void func_77624_a(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        lines.add("§b" + StatCollector.func_74838_a("erulindustry.jingwei.marker.tip"));
    }

    // Forge adds this overload after the vanilla SRG compile step.
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack item, int pass) {
        ItemStack stack = sample(item);
        IIcon icon = stack == null ? null : stack.func_77954_c();
        return icon == null ? super.func_77650_f(item) : icon;
    }

    @Override @SideOnly(Side.CLIENT)
    public int func_82790_a(ItemStack item, int pass) {
        ItemStack stack = sample(item);
        return stack == null ? super.func_82790_a(item, pass) : stack.func_77973_b().func_82790_a(stack, pass);
    }
}
