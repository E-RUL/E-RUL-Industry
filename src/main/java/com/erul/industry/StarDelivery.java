package com.erul.industry;

import gregtech.api.enums.OutputBusType;
import gregtech.api.interfaces.IOutputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.GTUtility;
import gregtech.api.util.ItemEjectionHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** TT clears the live output array after one attempt. Retain only the part a bus did not accept. */
public final class StarDelivery {
    private static final String KEY = "erulStarUnloadedCargo";
    private ItemStack pending;

    public static List<IOutputBus> storage(List<IOutputBus> busses) {
        // A locked void bus takes precedence over storage even with GT void protection enabled.
        List<IOutputBus> storage = new ArrayList<>(busses);
        storage.removeIf(bus -> bus.getBusType() == OutputBusType.Void);
        return storage;
    }

    public void finish(MTEMultiBlockBase machine, ItemStack product) {
        pending = product;
        if (!flush(machine)) machine.func_70296_d();
    }

    public boolean flush(MTEMultiBlockBase machine) {
        if (pending == null) return true;
        ItemEjectionHelper output = new ItemEjectionHelper(storage(machine.getOutputBusses()), true);
        if (output.ejectStack(pending) > 0) {
            output.commit();
            if (pending.field_77994_a == 0) pending = null;
            machine.func_70296_d();
        }
        return pending == null;
    }

    public void save(NBTTagCompound tag) {
        if (pending == null) tag.func_82580_o(KEY);
        else GTUtility.saveItem(tag, KEY, pending);
    }

    public void load(NBTTagCompound tag) {
        pending = tag.func_74764_b(KEY) ? GTUtility.loadItem(tag, KEY) : null;
    }
}
