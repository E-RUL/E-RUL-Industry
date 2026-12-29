package com.erul.industry;

import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import com.glodblock.github.common.item.ItemFluidDrop;
import com.glodblock.github.common.item.ItemFluidPacket;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToLongBiFunction;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

/** Positive, owned quantities only. Never attach the AE crafting table or a GT working copy. */
final class JingweiStock {
    static final int TYPES = 256;
    final Map<ItemId, Long> items = new LinkedHashMap<>();
    final Map<FluidId, Long> fluids = new LinkedHashMap<>();
    final Map<String, Long> aspects = new LinkedHashMap<>();

    static JingweiStock declared(IAEStack<?>[] inputs) {
        return declared(inputs, false);
    }

    static JingweiStock declaredOutputs(IAEStack<?>[] outputs) { return declared(outputs, true); }

    private static JingweiStock declared(IAEStack<?>[] inputs, boolean outputs) {
        if (inputs == null) return null;
        JingweiStock stock = new JingweiStock();
        for (IAEStack<?> input : inputs) if (input != null) {
            String aspect = outputs ? EssentiaWorks.aspect(input) : null;
            if (aspect == null ? !stock.add(input) : !put(stock.aspects, aspect, input.getStackSize())) return null;
        }
        return stock.empty() ? null : stock;
    }

    static JingweiStock delivered(InventoryCrafting table) {
        JingweiStock stock = new JingweiStock();
        for (int i = 0; i < table.func_70302_i_(); i++) {
            if (table instanceof MEInventoryCrafting) {
                IAEStack<?> input = ((MEInventoryCrafting) table).getAEStackInSlot(i);
                if (input != null && !stock.add(input)) return null;
            } else {
                ItemStack input = table.func_70301_a(i);
                if (input == null) continue;
                if (!stock.addPhysical(input, input.field_77994_a)) return null;
            }
        }
        return stock;
    }

    private boolean add(IAEStack<?> input) {
        if (input instanceof IAEFluidStack) return add(((IAEFluidStack) input).getFluidStack(), input.getStackSize());
        if (!(input instanceof IAEItemStack)) return false;
        return addPhysical(((IAEItemStack) input).getItemStack(), input.getStackSize());
    }
    private boolean addPhysical(ItemStack stack, long count) {
        if (stack == null || stack.func_77973_b() == null || count <= 0 || JingweiMarkers.carrier(stack)) return false;
        if (stack.func_77973_b() instanceof ItemFluidPacket) {
            long amount = ItemFluidPacket.getFluidAmount(stack);
            if (amount <= 0 || count > Long.MAX_VALUE / amount) return false;
            return add(ItemFluidPacket.getFluidStack(stack), amount * count);
        }
        if (stack.func_77973_b() instanceof ItemFluidDrop) return add(ItemFluidDrop.getFluidStack(stack), count);
        return add(stack, count);
    }

    NBTTagList networkEntries() {
        NBTTagList entries = new NBTTagList();
        items.forEach((id, count) -> entries.func_74742_a(AEItemStack.create(id.getItemStack(1)).setStackSize(count).toNBTGeneric()));
        fluids.forEach((id, count) -> entries.func_74742_a(AEFluidStack.create(id.getFluidStack(1)).setStackSize(count).toNBTGeneric()));
        aspects.forEach((tag, count) -> entries.func_74742_a(EssentiaWorks.Network.stack(tag, count).toNBTGeneric()));
        return entries;
    }

    boolean add(ItemStack stack, long count) {
        return stack != null && stack.func_77973_b() != null && put(items, ItemId.create(stack.func_77946_l()), count);
    }
    boolean add(FluidStack stack, long count) {
        return stack != null && stack.getFluid() != null && put(fluids, FluidId.create(stack.copy()), count);
    }
    private static <T> boolean put(Map<T, Long> map, T id, long n) {
        long old = map.getOrDefault(id, 0L);
        if (n <= 0 || n > Long.MAX_VALUE - old || old == 0 && map.size() >= TYPES) return false;
        map.put(id, old + n);
        return true;
    }

    boolean empty() { return items.isEmpty() && fluids.isEmpty() && aspects.isEmpty(); }
    long amount(ItemStack stack) { return items.getOrDefault(ItemId.create(stack), 0L); }
    long amount(FluidStack stack) { return fluids.getOrDefault(FluidId.create(stack), 0L); }

    boolean multipleOf(JingweiStock unit, long factor) {
        if (unit == null || unit.empty() || items.size() != unit.items.size() || fluids.size() != unit.fluids.size()
                || aspects.size() != unit.aspects.size()) return false;
        long copies = ratio(items, unit.items, factor);
        if (copies < 0) return false;
        copies = ratio(fluids, unit.fluids, copies);
        return copies >= 0 && ratio(aspects, unit.aspects, copies) > 0;
    }
    private static <T> long ratio(Map<T, Long> actual, Map<T, Long> unit, long copies) {
        for (Map.Entry<T, Long> e : unit.entrySet()) {
            long n = actual.getOrDefault(e.getKey(), 0L), size = e.getValue();
            if (n == 0 || n % size != 0 || copies != 0 && n / size != copies) return -1;
            copies = n / size;
        }
        return copies;
    }

    boolean accept(JingweiStock incoming) {
        if (!canAdd(items, incoming.items) || !canAdd(fluids, incoming.fluids)) return false;
        incoming.items.forEach((key, value) -> items.merge(key, value, Long::sum));
        incoming.fluids.forEach((key, value) -> fluids.merge(key, value, Long::sum));
        return true;
    }
    private static <T> boolean canAdd(Map<T, Long> map, Map<T, Long> incoming) {
        int size = map.size();
        for (Map.Entry<T, Long> entry : incoming.entrySet()) {
            long current = map.getOrDefault(entry.getKey(), 0L);
            if (entry.getValue() > Long.MAX_VALUE - current || current == 0 && ++size > TYPES) return false;
        }
        return true;
    }

    int available(int limit, ItemStack[] solids, FluidStack[] liquids) {
        if (limit <= 0 || solids.length + liquids.length == 0) return 0;
        for (ItemStack stack : solids) {
            if (stack.field_77994_a <= 0) return 0;
            limit = (int) Math.min(limit, amount(stack) / stack.field_77994_a);
        }
        for (FluidStack stack : liquids) {
            if (stack.amount <= 0) return 0;
            limit = (int) Math.min(limit, amount(stack) / stack.amount);
        }
        return limit;
    }

    // Both callers pass a condensed bill: PatternRoute or the already validated NAC plan.
    void debit(int copies, ItemStack[] solids, FluidStack[] liquids) {
        if (copies <= 0 || copies != available(copies, solids, liquids)) throw new IllegalStateException("Stale order");
        for (ItemStack stack : solids) subtract(items, ItemId.create(stack), (long) copies * stack.field_77994_a);
        for (FluidStack stack : liquids) subtract(fluids, FluidId.create(stack), (long) copies * stack.amount);
    }
    private static <T> void subtract(Map<T, Long> map, T id, long n) {
        long left = map.get(id) - n;
        if (left == 0) map.remove(id);
        else map.put(id, left);
    }

    void refund(Jingwei ledger) {
        send(items, (id, amount) -> ledger.returnItem(id.getItemStack(1), amount));
        send(fluids, (id, amount) -> ledger.returnFluid(id.getFluidStack(1), amount));
    }
    private static <T> void send(Map<T, Long> map, ToLongBiFunction<T, Long> deliver) {
        Iterator<Map.Entry<T, Long>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<T, Long> e = it.next();
            long left = e.getValue() - deliver.applyAsLong(e.getKey(), e.getValue());
            if (left > 0) e.setValue(left);
            else it.remove();
        }
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList solids = new NBTTagList(), liquids = new NBTTagList();
        items.forEach((id, count) -> {
            NBTTagCompound entry = id.getItemStack(1).func_77955_b(new NBTTagCompound());
            entry.func_74772_a("Qty", count);
            solids.func_74742_a(entry);
        });
        fluids.forEach((id, count) -> {
            NBTTagCompound entry = id.getFluidStack(1).writeToNBT(new NBTTagCompound());
            entry.func_74772_a("Qty", count);
            liquids.func_74742_a(entry);
        });
        tag.func_74782_a("Items", solids);
        tag.func_74782_a("Fluids", liquids);
        return tag;
    }
    void load(NBTTagCompound tag) {
        items.clear();
        fluids.clear();
        NBTTagList solids = tag.func_150295_c("Items", 10), liquids = tag.func_150295_c("Fluids", 10);
        for (int i = 0; i < solids.func_74745_c(); i++) {
            NBTTagCompound e = solids.func_150305_b(i);
            add(ItemStack.func_77949_a(e), e.func_74763_f("Qty"));
        }
        for (int i = 0; i < liquids.func_74745_c(); i++) {
            NBTTagCompound e = liquids.func_150305_b(i);
            add(FluidStack.loadFluidStackFromNBT(e), e.func_74763_f("Qty"));
        }
    }
}
