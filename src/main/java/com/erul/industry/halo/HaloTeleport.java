package com.erul.industry.halo;

import com.enderio.core.common.util.BlockCoord;
import crazypants.enderio.api.teleport.ITravelAccessable;
import crazypants.enderio.api.teleport.TravelSource;
import crazypants.enderio.config.Config;
import crazypants.enderio.teleport.TravelController;
import crazypants.enderio.teleport.packet.PacketTravelEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import serverutils.data.ClaimedChunks;

/** Ender IO's Staff of Teleportation, with the ring as the permission source. */
final class HaloTeleport {
    static final int BLINK=1, ANCHOR=2, BOTH=3, SEARCH=4;

    static int action(EntityPlayer p) {
        return p.func_70093_af() ? Config.teleportStaffSneakAction : Config.teleportStaffAction;
    }

    static String jump(EntityPlayerMP p,Halo.Request request) {
        if (p.field_70154_o!=null || p.field_70153_n!=null) return "请先离开坐骑或解除载客";
        int mode=action(p);
        if (mode==0 || (request.d!=BLINK && request.d!=ANCHOR && request.d!=SEARCH))
            return "当前权杖动作不可用";
        boolean anchor=request.d==ANCHOR;
        if ((anchor || request.d==SEARCH) && mode!=ANCHOR && mode!=BOTH) return "当前动作不使用旅行锚";
        if (request.d==BLINK && mode!=BLINK && mode!=BOTH) return "当前动作只能传送至旅行锚";
        World w=p.field_70170_p;
        int x=request.a,y=request.b,z=request.c;
        // The staff asks the server for a distant anchor when none was selected locally.
        if (!anchor && mode!=BLINK) {
            BlockCoord remote=TravelController.instance.findTravelDestination(p,TravelSource.TELEPORT_STAFF).orElse(null);
            if (remote!=null) {
                anchor=true;
                x=remote.x; y=remote.y; z=remote.z;
            } else if (request.d==SEARCH) return "未找到可用旅行锚或落点";
        }
        TravelSource source=anchor ? TravelSource.TELEPORT_STAFF : TravelSource.TELEPORT_STAFF_BLINK;
        double dx=x+.5-p.field_70165_t,dy=y+.5-p.field_70163_u-(anchor?p.func_70047_e():0),dz=z+.5-p.field_70161_v;
        double distance=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if (distance>source.getMaxDistanceTravelled()+2 || y<0 || y+(anchor?2:1)>=w.func_72800_K()
                || !w.func_72899_e(x,y,z)) return "目标超出范围或区块未加载";
        // Check the server's aim too. The native client searches nearby air above/below
        // the ray and rounds to a block. Allow for that and one movement update.
        Vec3 look=p.func_70040_Z();
        double projection=dx*look.field_72450_a+dy*look.field_72448_b+dz*look.field_72449_c;
        double angle=(anchor?Config.travelAnchorSnapAngle:0)+Math.toRadians(2);
        double tolerance=2.5+distance*Math.sin(angle);
        if (projection<0 || distance*distance-projection*projection>tolerance*tolerance) return "请重新瞄准目标";
        if (!w.func_72962_a(p,x,y,z) || ClaimedChunks.blockBlockInteractions(p,x,y,z,w.func_72805_g(x,y,z)))
            return "没有目标区域的操作权限";
        if (anchor) {
            TileEntity tile=w.func_147438_o(x,y,z);
            if (!Config.travelAnchorEnabled || !(tile instanceof ITravelAccessable)) return "旅行锚不可用";
            ITravelAccessable target=(ITravelAccessable)tile;
            if (!target.isVisible() || !target.canSeeBlock(p) || !target.canBlockBeAccessed(p)
                    || target.getRequiresPassword(p)) return "无权使用这个旅行锚";
        }
        BlockCoord landing=TravelController.instance.findValidDestination(p,source,new BlockCoord(x,y,z)).orElse(null);
        if (landing==null) return "目标空间不足或距离过远";
        return PacketTravelEvent.doServerTeleport(p,landing.x,landing.y,landing.z,0,false,source)?"":"传送被取消";
    }
}
