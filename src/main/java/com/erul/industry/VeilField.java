package com.erul.industry;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** 1200 units per percentage point. No chunk lookups or world tick handler. */
public final class VeilField extends WorldSavedData {
    static final int BACKGROUND = 12, MAX = 120000;
    private static final class Cell {
        int level;
        long tick;
        Cell(int level, long tick) { this.level = level; this.tick = tick; }
    }
    private final Map<Long, Cell> cells = new HashMap<>();
    public VeilField(String name) { super(name); }
    static VeilField get(World world) {
        String name = "erul_veil_" + world.field_73011_w.field_76574_g;
        VeilField field = (VeilField)world.func_72943_a(VeilField.class, name);
        if (field == null) {
            field = new VeilField(name);
            world.func_72823_a(name, field);
        }
        return field;
    }
    private static long key(int x, int z) { return ((long)x << 32) | (z & 0xffffffffL); }
    int level(int x, int z, long tick) {
        Cell c = cells.get(key(x, z));
        return c == null ? BACKGROUND : (int)Math.max(BACKGROUND, c.level - Math.max(0, tick - c.tick - 1));
    }
    boolean saturated(int x, int z, long tick) {
        for (int i=x-1; i<=x+1; i++) for (int k=z-1; k<=z+1; k++)
            if (level(i,k,tick) < MAX) return false;
        return true;
    }
    void excite(int x, int z, long tick) {
        for (int i=x-1; i<=x+1; i++) for (int k=z-1; k<=z+1; k++) {
            Cell c = cells.computeIfAbsent(key(i,k), id -> new Cell(BACKGROUND, tick-1));
            if (c.tick == tick) continue;
            c.level = Math.min(MAX, level(i,k,tick) + 30);
            c.tick = tick;
        }
        func_76185_a();
    }
    @Override public void func_76184_a(NBTTagCompound n) {
        cells.clear();
        NBTTagList list = n.func_150295_c("cells",10);
        for (int i=0; i<list.func_74745_c(); i++) {
            NBTTagCompound row = list.func_150305_b(i);
            cells.put(row.func_74763_f("pos"), new Cell(row.func_74762_e("level"), row.func_74763_f("tick")));
        }
    }
    @Override public void func_76187_b(NBTTagCompound n) {
        NBTTagList list = new NBTTagList();
        cells.forEach((pos,c) -> {
            NBTTagCompound row = new NBTTagCompound();
            row.func_74772_a("pos",pos);
            row.func_74772_a("tick",c.tick);
            row.func_74768_a("level",c.level);
            list.func_74742_a(row);
        });
        n.func_74782_a("cells",list);
    }
}
