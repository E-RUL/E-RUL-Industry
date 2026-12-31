package com.erul.industry;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** One viewer, one page. Real stacks remain in the GT inventory. Polling only simulates extraction. */
final class MagicMenu extends Container {
    static final int GUI = 10, START = 1, STOP = 2, PREV = 3, NEXT = 4;
    static final int FLAGS = 0, MASK = 1, TIER = 2, LP = 3, MANA = 4, ALTAR = 5, ME = 6,
        PAGE = 7, PAGES = 8, VIS = 9, ROW = 15, PER = 6, STRIDE = 18;
    static final String[] ELEMENTS = {"aer","terra","ignis","aqua","ordo","perditio"};
    final MagicHatch hatch;
    final int[] data = new int[ROW + PER * STRIDE];
    private final EntityPlayer viewer;
    private int page, poll;

    MagicMenu(EntityPlayer player, MagicHatch hatch) {
        this.hatch = hatch;
        viewer = player;
        for (int k = 0; k < 36; k++)
            func_75146_a(new Slot(player.field_71071_by, (k+9)%36, 14+k%9*18, 130+k/9*18+(k>=27?4:0)));
        for (int k = 0; k < (hatch.type == 2 ? 2 : 1); k++) {
            final int slot = k;
            func_75146_a(new Slot(hatch, k, 184, 134 + 32*k) {
                @Override public boolean func_75214_a(ItemStack stack) { return hatch.accepts(slot, stack); }
                @Override public int func_75219_a() { return 1; }
                @Override public boolean func_82869_a(EntityPlayer p) { return func_75145_c(p); }
            });
        }
    }

    @Override public boolean func_75145_c(EntityPlayer p) { return p == viewer && hatch.canUse(p); }
    @Override public ItemStack func_75144_a(int index, int button, int mode, EntityPlayer p) {
        if (!func_75145_c(p) || p.field_71070_bA != this || index >= field_75151_b.size()) return null;
        // Vanilla number-key swaps bypass Slot.getSlotStackLimit on 1.7.10.
        if (index >= 36 && mode == 2 && button >= 0 && button < 9) {
            ItemStack held = p.field_71071_by.field_70462_a[button];
            if (held != null && (held.field_77994_a != 1 || !hatch.accepts(index-36,held))) return null;
        }
        return super.func_75144_a(index,button,mode,p);
    }
    @Override public ItemStack func_82846_b(EntityPlayer p, int i) {
        if (!func_75145_c(p) || p.field_71070_bA != this || i < 0 || i >= field_75151_b.size()) return null;
        Slot from = func_75139_a(i);
        ItemStack source = from.func_75211_c();
        if (source == null || source.field_77994_a <= 0 || !from.func_82869_a(p)) return null;
        ItemStack copy = source.func_77946_l();
        if (i >= 36) {
            if (!func_75135_a(source,0,36,true)) return null;
        } else {
            int dest = 36;
            while (dest < field_75151_b.size() && (func_75139_a(dest).func_75216_d()
                    || !func_75139_a(dest).func_75214_a(source))) dest++;
            if (dest == field_75151_b.size()) return null;
            func_75139_a(dest).func_75215_d(source.func_77979_a(1));
        }
        if (source.field_77994_a == 0) from.func_75215_d(null);
        else from.func_75218_e();
        poll = 0;
        return copy;
    }
    @Override public boolean func_75140_a(EntityPlayer p,int action) {
        if (p.field_71070_bA != this || p.field_70170_p.field_72995_K || !func_75145_c(p)) return false;
        if (hatch.type != 1 && (action == START || action == STOP)) hatch.setCharging(action == START);
        else if (hatch.type == 0 && (action == PREV || action == NEXT))
            page = Math.max(0, Math.min(data[PAGES]-1, page+(action==PREV?-1:1)));
        else return false;
        poll = 0;
        return true;
    }

    private int[] snapshot() {
        int[] next = new int[data.length];
        next[FLAGS] = (hatch.charging ? 1 : 0) | (hatch.fault ? 2 : 0)
            | (hatch.getBaseMetaTileEntity().isAllowedToWork() ? 4 : 0);
        next[MASK] = hatch.waivers(0);
        if (hatch.type == 0) {
            if (MagicWorks.loaded(0)) aspects(next);
        } else if (hatch.type == 1 && MagicWorks.loaded(1)) {
            ItemStack orb = hatch.func_70301_a(0);
            next[TIER] = MagicSources.Soul.tier(orb);
            if (next[TIER] > 0) next[LP] = new MagicSources.Soul(orb).balance();
        } else if (hatch.type == 2) {
            next[MANA] = hatch.stored(MagicCost.MANA);
            next[ALTAR] = hatch.stored(MagicCost.ALTAR);
        }
        return next;
    }

    private void aspects(int[] next) {
        AspectHatch port = (AspectHatch) hatch;
        boolean mod = Loader.isModLoaded("thaumicenergistics");
        appeng.api.networking.IGrid grid = mod ? port.authorizedGrid() : null;
        next[ME] = !mod ? 0 : !port.isActive() ? 1 : grid == null ? 2 : 3;
        List<String> tags = new ArrayList<>(new TreeSet<>(thaumcraft.api.aspects.Aspect.aspects.keySet()));
        for (int i = 0; i < ELEMENTS.length; i++) {
            next[VIS+i] = hatch.stored(MagicCost.VIS+ELEMENTS[i]);
            tags.remove(ELEMENTS[i]);
        }
        tags.addAll(0,java.util.Arrays.asList(ELEMENTS));
        next[PAGES] = Math.max(1,(tags.size()+PER-1)/PER);
        next[PAGE] = page = Math.min(page,next[PAGES]-1);
        for (int k = 0; k < PER && page*PER+k < tags.size(); k++) {
            String tag = tags.get(page*PER+k);
            int row = ROW + k*STRIDE;
            next[row] = hatch.stored(MagicCost.ESSENCE+tag);
            if (grid != null) next[row+1] = MagicNetwork.extract(port,grid,tag,Integer.MAX_VALUE,true);
            for (int n = 0; n < tag.length() && n < 32; n++)
                next[row+2+n/2] |= tag.charAt(n) << (16*(n%2));
        }
    }
    String tag(int row) {
        StringBuilder s = new StringBuilder();
        for (int n = 0; n < 32; n++) {
            char c = (char)(data[row+2+n/2] >>> (16*(n%2)));
            if (c == 0) break;
            s.append(c);
        }
        return s.toString();
    }
    @Override public void func_75142_b() {
        super.func_75142_b();
        if (field_75149_d.isEmpty() || poll-- > 0 || !func_75145_c(viewer)) return;
        poll = 9;
        int[] next = snapshot();
        for (int i = 0; i < data.length; i++) if (data[i] != next[i]) {
            data[i] = next[i];
            for (Object listener : field_75149_d) {
                ICrafting client = (ICrafting) listener;
                client.func_71112_a(this,2*i,next[i]&65535);
                client.func_71112_a(this,2*i+1,next[i]>>>16);
            }
        }
    }
    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int id,int value) {
        int index = id/2;
        if (id < 0 || index >= data.length) return;
        if (id%2 == 0) data[index] = value&65535;
        else data[index] |= value<<16;
    }
}
