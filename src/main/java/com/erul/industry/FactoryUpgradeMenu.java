package com.erul.industry;

import com.erul.industry.FactoryUpgrades.Node;
import com.erul.industry.nac.ResearchPayment;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import java.util.Arrays;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

final class FactoryUpgradeMenu extends Container {
    static final int BACK = 64;
    final FactoryUpgrades tree;
    private final EntityPlayer player;
    private final IGregTechTileEntity base;
    private final int[] sent = new int[6];
    final int[] stock = new int[4];
    Node selected = new Node(0);
    final MegaLayout.Kind kind;
    ItemStack[] cost;
    private int refresh;

    FactoryUpgradeMenu(EntityPlayer player, IGregTechTileEntity base) {
        this.player = player;
        this.base = base;
        MegaIndustry host = (MegaIndustry) base.getMetaTileEntity();
        kind = host.kind;
        cost = selected.cost(kind);
        tree = base.isClientSide() ? new FactoryUpgrades() : host.upgrades();
        Arrays.fill(sent, -1);
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                int index = row == 3 ? col : 9 + row * 9 + col;
                func_75146_a(new Slot(player.field_71071_by, index, 14 + col * 18, 130 + 18 * row));
            }
        }
    }

    @Override public boolean func_75145_c(EntityPlayer viewer) {
        if (viewer != player || player.field_70170_p != base.getWorld()) return false;
        Object machine = base.getMetaTileEntity();
        return machine instanceof FactoryUpgrades.Host && (base.isClientSide()
            || (((FactoryUpgrades.Host) machine).upgrades() == tree && base.func_70300_a(player)));
    }

    @Override public ItemStack func_82846_b(EntityPlayer viewer, int slot) {
        return null; // The tree has no physical slots.
    }

    private void select(int id) {
        selected = new Node(id);
        cost = selected.cost(kind);
        Arrays.fill(stock, 0);
        // Two nodes of the same rank can cost identical quantities of different items.
        Arrays.fill(sent, 2, sent.length, -1);
        refresh = 0;
    }

    @Override public boolean func_75140_a(EntityPlayer viewer, int action) {
        if (!base.isServerSide() || !func_75145_c(viewer)) return false;
        if (action == BACK) {
            FMLNetworkHandler.openGui(player, Industry.instance, 6, base.getWorld(),
                base.getXCoord(), base.getYCoord(), base.getZCoord());
            return true;
        }
        if (action >= 0 && action < FactoryUpgrades.NODES) {
            if (action != selected.id) select(action);
            return true;
        }
        return false;
    }

    @Override public void func_75142_b() {
        super.func_75142_b();
        if (field_75149_d.isEmpty() || !base.isServerSide()) return;
        if (base.getMetaTileEntity() instanceof MegaIndustry) ResearchHub.sync((MegaIndustry) base.getMetaTileEntity());
        if (refresh-- <= 0) {
            refresh = 19;
            long[] have = ResearchPayment.preview(player, cost);
            for (int i = 0; i < cost.length; i++) stock[i] = (int) Math.min(have[i], cost[i].field_77994_a);
        }
        update(0, tree.packed());
        update(1, selected.id);
        for (int i = 0; i < stock.length; i++) update(2 + i, stock[i]);
    }

    private void update(int index, int value) {
        if (sent[index] == value) return;
        for (Object viewer : field_75149_d) ((ICrafting) viewer).func_71112_a(this, index, value);
        sent[index] = value;
    }

    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int index, int value) {
        if (index == 0) tree.unpack(value);
        else if (index == 1 && value >= 0 && value < FactoryUpgrades.NODES) {
            select(value);
        } else if (index >= 2 && index < stock.length + 2) stock[index - 2] = value;
    }
}
