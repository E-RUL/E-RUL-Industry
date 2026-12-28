package com.erul.industry;

import cpw.mods.fml.common.network.simpleimpl.*;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

/** One cell per player at 2 Hz. Only an explicit handheld scan reads the other eighty cells. */
public final class YaziSignal implements IMessage {
    int dim,x,z;
    long[] values;
    static void sample(World world,long tick) {
        if (world.field_73010_i.isEmpty()) return;
        FreeYazi stock=FreeYazi.get(world);
        for (Object who:world.field_73010_i) {
            if (!(who instanceof EntityPlayerMP) || who instanceof FakePlayer) continue;
            EntityPlayerMP p=(EntityPlayerMP)who;
            send(p,stock,(int)Math.floor(p.field_70165_t)>>4,(int)Math.floor(p.field_70161_v)>>4,0);
        }
    }
    static void map(EntityPlayerMP p,FreeYazi stock,int x,int z) { send(p,stock,x,z,4); }
    private static void send(EntityPlayerMP p,FreeYazi stock,int x,int z,int radius) {
        YaziSignal msg=new YaziSignal();
        msg.dim=p.field_71093_bK; msg.x=x; msg.z=z;
        msg.values=new long[radius==0?1:81];
        int i=0;
        for (int dz=-radius;dz<=radius;dz++) for (int dx=-radius;dx<=radius;dx++)
            msg.values[i++]=stock.amount(x+dx,z+dz);
        PulseSignal.channel.sendTo(msg,p);
    }
    @Override public void toBytes(ByteBuf b) {
        b.writeInt(dim).writeInt(x).writeInt(z).writeBoolean(values.length>1);
        for (long value:values) b.writeLong(value);
    }
    @Override public void fromBytes(ByteBuf b) {
        dim=b.readInt(); x=b.readInt(); z=b.readInt();
        values=new long[b.readBoolean()?81:1];
        for (int i=0;i<values.length;i++) values[i]=b.readLong();
    }
    public static final class Receive implements IMessageHandler<YaziSignal,IMessage> {
        @Override public IMessage onMessage(YaziSignal msg,MessageContext context) {
            AnomalyClient.accept(msg);
            return null;
        }
    }
}
