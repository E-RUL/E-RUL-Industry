package com.erul.industry;

import java.util.Arrays;
import net.minecraft.nbt.NBTTagCompound;

/** Actual transfers in the last twenty server ticks, shared by every link on a hatch. */
final class TransferMeter {
    private final int[] slots = new int[20];
    private long last = Long.MIN_VALUE;
    private int total;

    private int index(long tick) {
        return (int)Math.floorMod(tick, slots.length);
    }

    int total(long now) {
        if (last == now) return total;
        if (last == Long.MIN_VALUE || now - last >= slots.length) {
            Arrays.fill(slots, 0);
            total = 0;
        } else if (now < last) {
            // A clock reset must not release the same bandwidth twice.
            Arrays.fill(slots, 0);
            slots[index(now)] = total;
        } else {
            while (last < now) {
                int index = index(++last);
                total -= slots[index];
                slots[index] = 0;
            }
        }
        last = now;
        return total;
    }

    int recent(long now, int ticks) {
        total(now);
        int sum = 0;
        for (int age = 0; age < ticks; age++) sum += slots[index(now - age)];
        return sum;
    }

    void record(long now, int amount) {
        if (amount <= 0) return;
        total(now);
        slots[index(now)] += amount;
        total += amount;
    }

    void save(NBTTagCompound tag) {
        tag.func_74772_a("voidTick", last);
        tag.func_74783_a("voidTransfers", slots.clone());
    }

    void load(NBTTagCompound tag, int limit) {
        last = tag.func_74763_f("voidTick");
        int[] saved = tag.func_74759_k("voidTransfers");
        total = 0;
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i < saved.length ? Math.max(0, Math.min(saved[i], limit - total)) : 0;
            total += slots[i];
        }
    }
}
