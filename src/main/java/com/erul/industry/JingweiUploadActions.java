package com.erul.industry;

import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.container.AEBaseContainer;
import appeng.container.implementations.ContainerInterfaceTerminal;
import appeng.helpers.InventoryAction;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Server-side checks for terminals whose vanilla IInventory setter has no success result. */
public final class JingweiUploadActions {
    private JingweiUploadActions() {}

    private static boolean permitted(JingweiUploadSlots slots, EntityPlayer player, Object terminal) {
        if (!(terminal instanceof IActionHost) || !slots.func_70300_a(player)) return false;
        IGridNode terminalNode = ((IActionHost)terminal).getActionableNode();
        IGridNode hatch = slots.owner.getActionableNode();
        return hatch != null && terminalNode != null && terminalNode.isActive() && hatch.isActive()
            && terminalNode.getGrid() != null && terminalNode.getGrid() == hatch.getGrid();
    }

    // WTCT PlacePattern normally clears the whole output even when the target refuses.
    public static void wireless(IInventory target, int index, ItemStack offered, Slot output, AEBaseContainer terminal) {
        if (!(target instanceof JingweiUploadSlots)) {
            target.func_70299_a(index, offered);
            output.func_75215_d(null);
            return;
        }
        JingweiUploadSlots slots = (JingweiUploadSlots)target;
        EntityPlayer player = terminal.getPlayerInv().field_70458_d;
        if (player == null || player.field_71070_bA != terminal || !permitted(slots, player, terminal.getTarget())
                || offered == null || offered.field_77994_a < 1 || !ItemStack.func_77989_b(offered, output.func_75211_c())) return;
        ItemStack unit = offered.func_77946_l();
        unit.field_77994_a = 1;
        ItemStack remainder = offered.field_77994_a == 1 ? null : offered.func_77946_l();
        if (remainder != null) remainder.field_77994_a--;
        if (!slots.put(index, unit)) return;
        try {
            output.func_75215_d(remainder);
        } finally {
            if (!ItemStack.func_77989_b(remainder, output.func_75211_c())) slots.owner.removeAt(index, false);
            terminal.func_75142_b();
        }
    }

    // Intercept only the first bounds check in AE's doAction. Return zero once handled
    // so its normal "credit the player, then clear the slot" sequence cannot also run.
    public static int terminalSize(IInventory inventory, ContainerInterfaceTerminal terminal,
            EntityPlayerMP player, InventoryAction action, int index, IActionHost anchor) {
        if (!(inventory instanceof JingweiUploadSlots)) return inventory.func_70302_i_();
        JingweiUploadSlots slots = (JingweiUploadSlots)inventory;
        if (player == null || terminal.getPlayerInv() != player.field_71071_by || index < 0
                || index >= slots.func_70302_i_() || !permitted(slots, player, anchor)) return 0;
        InventoryPlayer inv = player.field_71071_by;
        if (action == InventoryAction.PICKUP_OR_SET_DOWN) {
            ItemStack held = inv.func_70445_o();
            if (held == null) {
                ItemStack item = slots.owner.removeAt(index, false);
                if (item != null) inv.func_70437_b(item);
            } else if (held.field_77994_a > 0) {
                ItemStack one = held.func_77946_l();
                one.field_77994_a = 1;
                if (slots.put(index, one)) {
                    if (--held.field_77994_a == 0) inv.func_70437_b(null);
                }
            }
        } else if (action == InventoryAction.SHIFT_CLICK) {
            withdraw(slots.owner, index, inv);
        } else if (action == InventoryAction.MOVE_REGION) {
            for (int i = 0; i < slots.func_70302_i_(); i++)
                if (slots.owner.slots.containsKey(i) && !withdraw(slots.owner, i, inv)) break;
        }
        terminal.scheduleUpdate();
        inv.func_70296_d();
        player.func_71113_k();
        return 0;
    }

    // Reserve room before debit. Never use creative inventory's discard-overflow path.
    private static boolean withdraw(Jingwei owner, int index, InventoryPlayer inv) {
        ItemStack check = owner.removeAt(index, true);
        if (check == null) return true;
        int free = -1;
        for (int i = 0; i < inv.field_70462_a.length; i++) {
            ItemStack at = inv.field_70462_a[i];
            if (at == null) {
                if (free < 0) free = i;
            } else if (at.field_77994_a < Math.min(at.func_77976_d(), inv.func_70297_j_())
                    && at.func_77969_a(check) && ItemStack.func_77970_a(at, check)) {
                free = i;
                break;
            }
        }
        if (free < 0) return false;
        ItemStack result = owner.removeAt(index, false);
        if (result != null) {
            if (inv.field_70462_a[free] == null) inv.field_70462_a[free] = result;
            else inv.field_70462_a[free].field_77994_a++;
        }
        return true;
    }
}
