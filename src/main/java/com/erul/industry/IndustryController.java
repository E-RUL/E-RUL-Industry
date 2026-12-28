package com.erul.industry;

import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import java.util.List;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/** Keep the GT server data for integrations, but show one controller status in WAILA. */
public abstract class IndustryController<T extends IndustryController<T>> extends MTEExtendedPowerMultiBlockBase<T> {
    protected IndustryController(int id, String name, String title) { super(id, name, title); }
    protected IndustryController(String name) { super(name); }

    protected abstract String shortStatus();

    @Override public final void getExtraWailaNBT(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag,
            World world, int x, int y, int z) {
        tag.func_74778_a("erulStatus", shortStatus());
    }

    @Override public final void getWailaBody(ItemStack stack, List<String> lines, IWailaDataAccessor accessor,
            IWailaConfigHandler config) {
        String text = accessor.getNBTData().func_74779_i("erulStatus");
        if (!text.isEmpty()) lines.add(text.startsWith("erul.matrix.") ? StatCollector.func_74838_a(text) : text);
    }
}
