package com.erul.industry;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import io.netty.buffer.ByteBuf;

/** Server heartbeats carry an oriented design origin, independent of the controller's visible chunk. */
public final class PlantSignal implements IMessage {
    int dim,x,y,z,kind,groups,branch,age,dx,dz,basis;
    static void send(IGregTechTileEntity b,PlantLayout.Kind kind,int groups,int branch,int age) {
        PlantSignal msg=new PlantSignal();
        int[] origin=PlantStructure.position(b,kind,0,0,0),right=PlantStructure.position(b,kind,1,0,0);
        msg.x=origin[0]; msg.y=origin[1]; msg.z=origin[2]; msg.dx=right[0]-msg.x; msg.dz=right[2]-msg.z;
        msg.basis=msg.dz*b.getFrontFacing().offsetX-msg.dx*b.getFrontFacing().offsetZ;
        msg.dim=b.getWorld().field_73011_w.field_76574_g;
        msg.kind=kind.ordinal(); msg.groups=groups; msg.branch=branch; msg.age=age;
        PulseSignal.channel.sendToAllAround(msg,new NetworkRegistry.TargetPoint(msg.dim,b.getXCoord(),b.getYCoord(),b.getZCoord(),256));
    }
    static void magnet(IGregTechTileEntity b, int load, int mode, int age) {
        PlantSignal msg = new PlantSignal();
        msg.dim = b.getWorld().field_73011_w.field_76574_g;
        msg.x = b.getXCoord(); msg.y = b.getYCoord(); msg.z = b.getZCoord();
        msg.dx = -b.getFrontFacing().offsetZ;
        msg.dz = b.getFrontFacing().offsetX;
        msg.basis = 1;
        msg.kind = 4; msg.groups = load; msg.branch = mode; msg.age = age;
        PulseSignal.channel.sendToAllAround(msg, new NetworkRegistry.TargetPoint(msg.dim, msg.x, msg.y, msg.z, 256));
    }
    @Override public void toBytes(ByteBuf b) {
        b.writeInt(dim).writeInt(x).writeInt(y).writeInt(z).writeByte(dx).writeByte(dz).writeByte(basis);
        b.writeByte(kind).writeByte(groups).writeByte(branch).writeShort(age);
    }
    @Override public void fromBytes(ByteBuf b) {
        dim=b.readInt(); x=b.readInt(); y=b.readInt(); z=b.readInt(); dx=b.readByte(); dz=b.readByte(); basis=b.readByte();
        kind=b.readByte(); groups=b.readByte(); branch=b.readByte(); age=b.readUnsignedShort();
    }
    public static final class Receive implements IMessageHandler<PlantSignal,IMessage> {
        @Override public IMessage onMessage(PlantSignal message,MessageContext context) {
            PlantRenderer.accept(message);
            return null;
        }
    }
}
