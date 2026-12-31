package com.erul.industry;

import appeng.api.implementations.guiobjects.IGuiItemObject;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.util.AECableType;
import appeng.container.implementations.ContainerRenamer;
import appeng.helpers.ICustomNameObject;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

/** Per-open adapter. AE requires a tile, part or GUI object, not a GT meta-tile. */
final class JingweiName implements IGuiItemObject, ICustomNameObject, IActionHost {
    static final int GUI = 11;
    private final EntityPlayer player;
    private final Jingwei master;
    private ContainerRenamer window;

    JingweiName(EntityPlayer player, Jingwei master) {
        this.player = player;
        this.master = master;
    }

    private boolean allowed() {
        return master.getBaseMetaTileEntity() != null && player.field_70170_p == master.getBaseMetaTileEntity().getWorld()
            && master.access(player) && master.getBaseMetaTileEntity().func_70300_a(player);
    }

    Object container() {
        if (!allowed()) return null;
        return window = new ContainerRenamer(player.field_71071_by, this) {
            @Override public boolean func_75145_c(EntityPlayer p) {
                return p == player && allowed() && super.func_75145_c(p);
            }
            @Override protected boolean hasAccess(appeng.api.config.SecurityPermissions permission, boolean power) {
                return allowed() && (!master.isActive() || super.hasAccess(permission, power));
            }
        };
    }

    @SideOnly(Side.CLIENT) Object screen() {
        return new appeng.client.gui.implementations.GuiRenamer(player.field_71071_by, this);
    }

    static String clean(String text) {
        if (text == null) return "";
        String name = text.replaceAll("[\\p{Cntrl}§]", "").trim();
        return name.substring(0, name.offsetByCodePoints(0, Math.min(48, name.codePointCount(0, name.length()))));
    }

    @Override public void setCustomName(String name) {
        if (window == null || player.field_71070_bA != window || !window.func_75145_c(player)) return;
        String next = clean(name);
        if (master.alias.equals(next)) return;
        master.alias = next;
        master.dirty();
        master.gridChanged();
    }
    @Override public boolean hasCustomName() { return !master.alias.isEmpty(); }
    @Override public String getCustomName() { return master.alias; }
    @Override public ItemStack getItemStack() { return master.getSelfRep(); }
    @Override public IGridNode getActionableNode() { return master.getActionableNode(); }
    @Override public IGridNode getGridNode(ForgeDirection side) { return master.getGridNode(side); }
    @Override public AECableType getCableConnectionType(ForgeDirection side) { return master.getCableConnectionType(side); }
    @Override public void securityBreak() {}
}
