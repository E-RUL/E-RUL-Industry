package com.erul.industry;

import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.util.IInterfaceViewable;
import java.util.ArrayDeque;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * One stable AE view, never a second inventory. Readers, including the terminal's
 * multiplier buttons, see detached stacks. Only the server transfer paths have a writer.
 */
public final class JingweiUploadSlots implements IInventory {
    final Jingwei owner;
    private static final ThreadLocal<ArrayDeque<Transfer>> transfers = new ThreadLocal<>();

    JingweiUploadSlots(Jingwei owner) { this.owner = owner; }

    // TT, NeoECO and GTNR check the player's grid and verify the destination on readback.
    // Carry that player through their player-less IInventory calls for local permissions.
    private static final class Transfer {
        final EntityPlayer player;
        JingweiUploadSlots from;
        JingweiPattern removed;
        JingweiUploadSlots rejectedBy;
        ItemStack rejected;
        Slot output;
        ItemStack original, remainder;
        JingweiUploadSlots pool;
        boolean committed;
        Transfer(EntityPlayer player) { this.player = player; }
    }
    public static void enter(EntityPlayer player) { push(new Transfer(player)); }
    private static void push(Transfer t) {
        ArrayDeque<Transfer> list = transfers.get();
        if (list == null) transfers.set(list = new ArrayDeque<>());
        list.push(t);
    }
    // GTNR removes the source before its own try/finally. Check that the debit
    // actually happened and keep a copy for exceptions raised by the output slot.
    public static void enterPool(EntityPlayer player, IInterfaceViewable provider, ItemStack plate, Slot output) {
        Transfer t = new Transfer(player);
        if (provider instanceof Jingwei) {
            t.pool = ((Jingwei)provider).uploadSlots;
            t.output = output;
            if (plate != null && plate.field_77994_a > 0 && output != null
                    && ItemStack.func_77989_b(plate, output.func_75211_c())) {
                t.original = plate.func_77946_l();
                if (plate.field_77994_a > 1) {
                    t.remainder = plate.func_77946_l();
                    t.remainder.field_77994_a--;
                }
            }
        }
        push(t);
    }
    public static void leave() {
        ArrayDeque<Transfer> list = transfers.get();
        Transfer t = list.pop();
        if (list.isEmpty()) transfers.remove();
        if (t.original != null && !t.committed) {
            try {
                if (ItemStack.func_77989_b(t.remainder, t.output.func_75211_c())) t.output.func_75215_d(t.original);
            } catch (RuntimeException failure) {
                org.apache.logging.log4j.LogManager.getLogger("erulindustry").error("GTNR 样板槽回退回调失败", failure);
            }
        }
    }

    @Override public int func_70302_i_() { return owner.visibleCapacity(); }
    @Override public ItemStack func_70301_a(int slot) {
        JingweiPattern p = owner.slots.get(slot);
        return p == null ? null : p.encoded.func_77946_l();
    }
    private boolean vacant(int slot, ItemStack stack) {
        return slot >= 0 && slot < owner.capacity && !owner.locked && !owner.slots.containsKey(slot)
            && stack != null && stack.field_77994_a == 1 && stack.func_77973_b() instanceof ICraftingPatternItem;
    }
    @Override public boolean func_94041_b(int slot, ItemStack stack) {
        if (!vacant(slot, stack)) return false;
        ArrayDeque<Transfer> list = transfers.get();
        Transfer t = list == null ? null : list.peek();
        if (t != null && t.pool == this && t.original == null) return false;
        // A rejected plate can otherwise be decoded again at each of 4096 vacant slots.
        if (t != null && t.rejectedBy == this && ItemStack.func_77989_b(t.rejected, stack)) return false;
        if (t == null ? !owner.operational() : !func_70300_a(t.player)) return false;
        if (!duplicate(stack) && owner.canInstall(stack.func_77946_l(), slot)) return true;
        if (t != null) {
            t.rejectedBy = this;
            t.rejected = stack.func_77946_l();
        }
        return false;
    }
    @Override public boolean func_70300_a(EntityPlayer player) {
        return player != null && owner.operational() && !owner.locked && owner.permits(player);
    }

    private boolean duplicate(ItemStack source) {
        // Duplicate checks in other mods vary. A second exact board must remain with the sender.
        for (JingweiPattern p : owner.slots.values())
            if (ItemStack.func_77989_b(p.encoded, source)) return true;
        return false;
    }
    boolean put(int slot, ItemStack source) {
        return vacant(slot, source) && !duplicate(source) && owner.installAt(source.func_77946_l(), slot) != null;
    }
    @Override public void func_70299_a(int slot, ItemStack stack) {
        ArrayDeque<Transfer> list = transfers.get();
        if (list == null || list.isEmpty()) return;
        Transfer t = list.peek();
        // A failed external undo must also restore per-board settings and binding.
        if (stack != null && t.from == this && t.removed != null && slot == t.removed.slot
                && ItemStack.func_77989_b(stack, t.removed.encoded) && !owner.slots.containsKey(slot)) {
            owner.network.changed(t.removed);
            owner.slots.put(slot, t.removed);
            t.removed = null;
            owner.catalogue();
            owner.schedule();
            return;
        }
        if (!func_70300_a(t.player)) return;
        t.rejectedBy = null;
        if (stack != null) {
            if (t.pool == this) {
                if (t.original == null || t.committed || !vacant(slot, stack)
                        || !ItemStack.func_77989_b(t.remainder, t.output.func_75211_c())) return;
                try {
                    put(slot, stack);
                } finally {
                    // Catalogue callbacks can run after the authoritative slot was committed.
                    t.committed = ItemStack.func_77989_b(stack, func_70301_a(slot));
                }
            } else put(slot, stack);
        } else {
            JingweiPattern p = owner.slots.get(slot);
            if (p != null && owner.removeAt(slot, false) != null) {
                t.from = this;
                t.removed = p;
            }
        }
    }

    // No side automation or implicit extraction when a window closes.
    @Override public ItemStack func_70298_a(int slot, int count) { return null; }
    @Override public ItemStack func_70304_b(int slot) { return null; }
    @Override public int func_70297_j_() { return 1; }
    @Override public String func_145825_b() { return owner.getName(); }
    @Override public boolean func_145818_k_() { return true; }
    @Override public void func_70296_d() { /* installAt/removeAt notify the ME grid */ }
    @Override public void func_70295_k_() {}
    @Override public void func_70305_f() {}
}
