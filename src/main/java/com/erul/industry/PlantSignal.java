package com.erul.industry;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.WeakHashMap;

/** Server heartbeats carry an oriented design origin, independent of the controller's visible chunk. */
public final class PlantSignal implements IMessage {
    static final int CAPTURE_INTERVAL = 4;
    int dim,x,y,z,kind,groups,branch,age,dx,dz,basis;
    int lockX, lockY, lockZ;

    // Server tick thread only. A sample retains neither the controller nor the rift's observers.
    private static final Map<IGregTechTileEntity, Sample> samples = new WeakHashMap<>();
    private static final class Sample {
        String target;
        long sent;
    }

    private static PlantSignal oriented(IGregTechTileEntity b, PlantLayout.Kind kind) {
        PlantSignal msg = new PlantSignal();
        int[] origin = PlantStructure.position(b, kind, 0, 0, 0);
        int[] right = PlantStructure.position(b, kind, 1, 0, 0);
        msg.x = origin[0]; msg.y = origin[1]; msg.z = origin[2];
        msg.dx = right[0] - msg.x; msg.dz = right[2] - msg.z;
        msg.basis = msg.dz * b.getFrontFacing().offsetX - msg.dx * b.getFrontFacing().offsetZ;
        msg.dim = b.getWorld().field_73011_w.field_76574_g;
        msg.kind = kind.ordinal();
        return msg;
    }

    static void send(IGregTechTileEntity b, PlantLayout.Kind kind, int groups, int branch, int age) {
        // A recent active tick is not proof of current intake (full buffer or depleted shared quota).
        if (kind == PlantLayout.Kind.DISH) return;
        PlantSignal msg = oriented(b, kind);
        msg.groups = groups; msg.branch = branch; msg.age = age;
        PulseSignal.channel.sendToAllAround(msg, new NetworkRegistry.TargetPoint(msg.dim, b.getXCoord(), b.getYCoord(), b.getZCoord(), 256));
    }

    /** Called only after claimEscape has returned the actual intake. Never resolve a second target here. */
    static void capture(IGregTechTileEntity b, RiftLedger.Rift r, int collected) {
        if (collected <= 0 || r == null || r.dimension != b.getWorld().field_73011_w.field_76574_g) return;
        long now = b.getWorld().func_82737_E();
        Sample sample = samples.computeIfAbsent(b, tile -> new Sample());
        if (sample.target != null && sample.target.equals(r.id) && now >= sample.sent && now - sample.sent < CAPTURE_INTERVAL) return;
        PlantSignal msg = oriented(b, PlantLayout.Kind.DISH);
        msg.aim(r.x, r.y, r.z);
        msg.age = collected;
        if (!msg.validCapture()) return;
        sample.target = r.id;
        sample.sent = now;
        PulseSignal.channel.sendToAllAround(msg, new NetworkRegistry.TargetPoint(msg.dim,
            msg.x - msg.dz * msg.basis * 33, msg.y + 36, msg.z + msg.dx * msg.basis * 33, 256));
    }

    // Inverse of the renderer's rotation and optional reflection, relative to the server's dish axis.
    void aim(int targetX, int targetY, int targetZ) {
        int xOffset = targetX - x, zOffset = targetZ - z;
        lockX = dx * xOffset + dz * zOffset;
        lockY = targetY - y - 36;
        lockZ = basis * (dx * zOffset - dz * xOffset) - 33;
    }

    boolean validCapture() {
        long distance2 = (long)lockX * lockX + (long)lockY * lockY + (long)lockZ * lockZ;
        return age > 0 && lockZ < 0 && Math.abs(lockX) <= -lockZ && distance2 <= 640 * 640;
    }
    static void machine(IGregTechTileEntity b, int kind, int load, int mode, int age) {
        PlantSignal msg = new PlantSignal();
        msg.dim = b.getWorld().field_73011_w.field_76574_g;
        msg.x = b.getXCoord(); msg.y = b.getYCoord(); msg.z = b.getZCoord();
        // The magnet uses its own right-handed coordinates. UV layers use StructureLib's local X.
        msg.basis = kind == 4 ? 1 : -1;
        msg.dx = -msg.basis * b.getFrontFacing().offsetZ;
        msg.dz = msg.basis * b.getFrontFacing().offsetX;
        msg.kind = kind; msg.groups = load; msg.branch = mode; msg.age = age;
        PulseSignal.channel.sendToAllAround(msg, new NetworkRegistry.TargetPoint(msg.dim, msg.x, msg.y, msg.z, 256));
    }
    @Override public void toBytes(ByteBuf b) {
        b.writeInt(dim).writeInt(x).writeInt(y).writeInt(z).writeByte(dx).writeByte(dz).writeByte(basis);
        b.writeByte(kind).writeByte(groups).writeByte(branch).writeShort(age);
        if (kind == 0) b.writeShort(lockX).writeShort(lockY).writeShort(lockZ);
    }
    @Override public void fromBytes(ByteBuf b) {
        dim=b.readInt(); x=b.readInt(); y=b.readInt(); z=b.readInt(); dx=b.readByte(); dz=b.readByte(); basis=b.readByte();
        kind=b.readByte(); groups=b.readByte(); branch=b.readByte(); age=b.readUnsignedShort();
        if (kind == 0 && b.readableBytes() >= 6) {
            lockX = b.readShort(); lockY = b.readShort(); lockZ = b.readShort();
        }
    }
    public static final class Receive implements IMessageHandler<PlantSignal,IMessage> {
        @Override public IMessage onMessage(PlantSignal message,MessageContext context) {
            PlantRenderer.accept(message);
            return null;
        }
    }
}
