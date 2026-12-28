package com.erul.industry.nac;

import java.util.List;
import mcp.mobius.waila.api.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class RoomWaila implements IWailaDataProvider {
    public static void register(IWailaRegistrar r) {
        r.registerBodyProvider(new RoomWaila(),NacModule.class);
    }
    public ItemStack getWailaStack(IWailaDataAccessor a,IWailaConfigHandler c) { return null; }
    public List<String> getWailaHead(ItemStack s,List<String> lines,IWailaDataAccessor a,IWailaConfigHandler c) { return lines; }
    public List<String> getWailaTail(ItemStack s,List<String> lines,IWailaDataAccessor a,IWailaConfigHandler c) { return lines; }
    public NBTTagCompound getNBTData(EntityPlayerMP p,TileEntity t,NBTTagCompound n,World w,int x,int y,int z) { return n; }
    public List<String> getWailaBody(ItemStack s,List<String> lines,IWailaDataAccessor a,IWailaConfigHandler c) {
        TileEntity t=a.getTileEntity();
        describe(DispatchMachine.resolve(t),lines);
        return lines;
    }
    static void describe(DispatchTile t,List<String> lines){
        if(t!=null){
            int f=((DispatchTile)t).display;
            String status;
            if ((f & 8) == 0) status = (f & 7) != 0 ? "等待 NAC 成型" : "控制室未成型";
            else if ((f & DispatchTile.DRAINING) != 0) status = "暂停中";
            else if ((f & DispatchTile.FAULT) != 0) status = "§c运行异常";
            else if ((f & DispatchTile.ACTIVE) != 0) status = "§b加工中";
            else status = (f & 16) != 0 ? "已启用" : "待机";
            lines.add("分配器  " + status);
        }
    }
}
