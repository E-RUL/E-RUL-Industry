package com.erul.industry;

import com.glodblock.github.common.item.ItemFluidDrop;
import com.glodblock.github.common.item.ItemFluidPacket;
import com.erul.industry.halo.HaloMarker;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.IDamagableItem;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTUtility;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIsaMill;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

/** Type selectors only. Neither map is an IInventory or a tank. */
final class JingweiMarkers {
    private static final String TT_ITEM = "tenkeitech:pattern_catalyst_marker";
    private static final String CIRCUIT = "erulJingweiCircuit";
    final Map<Integer, ItemStack> items = new TreeMap<>();
    final Map<Integer, FluidStack> fluids = new TreeMap<>();
    final int capacity;
    private final boolean paid;

    JingweiMarkers(int capacity) { this(capacity, false); }
    JingweiMarkers(int capacity, boolean paid) {
        this.capacity = capacity;
        this.paid = paid;
    }

    boolean empty() { return items.isEmpty() && fluids.isEmpty(); }
    ItemStack[] items() { return items.values().toArray(new ItemStack[0]); }
    FluidStack[] fluids() { return fluids.values().toArray(new FluidStack[0]); }

    // TT is optional. A tag copied onto an unrelated ingredient must never waive its price.
    static boolean carrier(ItemStack stack) {
        return stack.func_77973_b() instanceof HaloMarker
            || TT_ITEM.equals(Item.field_150901_e.func_148750_c(stack.func_77973_b()))
            || stack.func_77978_p() != null && stack.func_77978_p().func_74764_b(CIRCUIT)
                && GTUtility.isAnyIntegratedCircuit(stack);
    }

    boolean record(ItemStack carrier) {
        NBTTagCompound tag = carrier.func_77978_p();
        if (tag == null) return false;
        ItemStack sample;
        boolean local = carrier.func_77973_b() instanceof HaloMarker;
        if (local || TT_ITEM.equals(Item.field_150901_e.func_148750_c(carrier.func_77973_b()))) {
            sample = HaloMarker.decode(carrier);
            if (sample == null || sample.field_77994_a < 0 || GTUtility.isAnyIntegratedCircuit(sample)) return false;
        } else {
            if (!GTUtility.isAnyIntegratedCircuit(carrier) || !tag.func_150297_b(CIRCUIT, 1)
                    || tag.func_74771_c(CIRCUIT) != 1) return false;
            sample = carrier.func_77946_l();
            sample.func_77978_p().func_82580_o(CIRCUIT);
            if (sample.func_77978_p().func_82582_d()) sample.func_77982_d(null);
        }
        for (ItemStack previous : items.values()) {
            if (sample.func_77969_a(previous) && ItemStack.func_77970_a(sample, previous)) return true;
        }
        return set(items.size(), false, sample);
    }

    // GT++ stores wear in custom NBT for some components even when the GT slot reads zero.
    static boolean reusable(ItemStack tool) {
        if (tool.field_77994_a != 0 || tool.func_77973_b() == null || tool.func_77958_k() > 0
                || tool.func_77973_b() instanceof IDamagableItem || carrier(tool)
                || tool.func_77973_b() instanceof ItemFluidPacket || tool.func_77973_b() instanceof ItemFluidDrop
                || "tenkeitech:universal_wand".equals(Item.field_150901_e.func_148750_c(tool.func_77973_b()))) return false;
        ItemStack sample = tool.func_77946_l();
        sample.field_77994_a = 1;
        return !AssemblyLineUtils.isItemDataStick(sample) && !ItemList.Tool_DataOrb.isStackEqual(sample, false, true)
            && !MTEChemicalPlant.isCatalyst(sample) && !MTEIsaMill.isMillingBall(sample);
    }

    boolean set(int index, boolean liquid, ItemStack sample) {
        if (index < 0 || index >= capacity) return false;
        if (sample == null) {
            return liquid ? fluids.remove(index) != null : items.remove(index) != null;
        }
        if (sample.func_77973_b() == null || carrier(sample)) return false;
        ItemStack probe = sample.func_77946_l();
        probe.field_77994_a = 1;
        if (liquid) {
            FluidStack fluid;
            if (probe.func_77973_b() instanceof ItemFluidPacket) fluid = ItemFluidPacket.getFluidStack(probe);
            else if (probe.func_77973_b() instanceof ItemFluidDrop) fluid = ItemFluidDrop.getFluidStack(probe);
            else fluid = GTUtility.getFluidFromContainerOrFluidDisplay(probe);
            if (fluid == null || fluid.getFluid() == null) return false;
            FluidStack mark = fluid.copy();
            mark.amount = 0;
            fluids.put(index, mark);
        } else {
            probe.field_77994_a = 0;
            if (!paid && !reusable(probe)) return false;
            items.put(index, probe);
        }
        return true;
    }

    ItemStack display(int index, boolean liquid) {
        if (liquid) {
            FluidStack mark = fluids.get(index);
            if (mark == null) return null;
            FluidStack display = mark.copy();
            display.amount = 1;
            return ItemFluidPacket.newDisplayStack(display);
        }
        ItemStack mark = items.get(index);
        if (mark == null) return null;
        ItemStack display = mark.func_77946_l();
        display.field_77994_a = 1;
        return display;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList solids = new NBTTagList(), liquids = new NBTTagList();
        items.forEach((slot, item) -> {
            NBTTagCompound e = item.func_77955_b(new NBTTagCompound());
            e.func_74768_a("Pos", slot);
            solids.func_74742_a(e);
        });
        fluids.forEach((slot, fluid) -> {
            NBTTagCompound e = fluid.writeToNBT(new NBTTagCompound());
            e.func_74768_a("Pos", slot);
            liquids.func_74742_a(e);
        });
        tag.func_74782_a("ItemTypes", solids);
        tag.func_74782_a("FluidTypes", liquids);
        return tag;
    }
    void load(NBTTagCompound tag) {
        items.clear();
        fluids.clear();
        NBTTagList solids = tag.func_150295_c("ItemTypes", 10), liquids = tag.func_150295_c("FluidTypes", 10);
        for (int i = 0; i < solids.func_74745_c(); i++) {
            NBTTagCompound e = solids.func_150305_b(i);
            int index = e.func_74762_e("Pos");
            ItemStack item = ItemStack.func_77949_a(e);
            if (index >= 0 && index < capacity && item != null) {
                item.field_77994_a = 0;
                items.put(index, item);
            }
        }
        for (int i = 0; i < liquids.func_74745_c(); i++) {
            NBTTagCompound e = liquids.func_150305_b(i);
            int index = e.func_74762_e("Pos");
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(e);
            if (index >= 0 && index < capacity && fluid != null) {
                fluid.amount = 0;
                fluids.put(index, fluid);
            }
        }
    }
}
