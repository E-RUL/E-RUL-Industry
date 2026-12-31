package com.erul.industry;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.*;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.world.World;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

public final class PulseSignal implements IMessage {
    static SimpleNetworkWrapper channel;
    private static final int RANGE=704;
    String id;
    boolean advancing;
    int collapse,closing,mask,rotation,paid;
    int dim,x,y,z,phase,age,progress,flow;
    static void init(){
        channel=NetworkRegistry.INSTANCE.newSimpleChannel("erul.pulse");
        channel.registerMessage(Receive.class,PulseSignal.class,0,Side.CLIENT);
        channel.registerMessage(Impact.Receive.class,Impact.class,1,Side.CLIENT);
        channel.registerMessage(PlantSignal.Receive.class,PlantSignal.class,2,Side.CLIENT);
        channel.registerMessage(OutputPanel.Receive.class,OutputPanel.class,4,Side.CLIENT);
        channel.registerMessage(YaziSignal.Receive.class,YaziSignal.class,3,Side.CLIENT);
        if(cpw.mods.fml.common.FMLCommonHandler.instance().getSide().isClient())PulseRenderer.register();
    }
    static void send(World w,int x,int y,int z,int phase,int age,int progress,int flow,String id,boolean advancing){
        PulseSignal s=new PulseSignal();
        s.dim=w.field_73011_w.field_76574_g;s.x=x;s.y=y;s.z=z;
        s.id=id;s.advancing=advancing;s.phase=phase;s.age=age;s.progress=progress;s.flow=flow;
        channel.sendToAllAround(s,new NetworkRegistry.TargetPoint(s.dim,x+.5,y+.5,z+.5,RANGE));
    }
    static PulseSignal snapshot(RiftLedger.Rift r){
        PulseSignal s=new PulseSignal();
        s.dim=r.dimension;s.x=r.x;s.y=r.y;s.z=r.z;
        s.id=r.id;s.phase=PulseTile.SHOT;s.age=r.age;s.progress=r.loss;s.flow=r.power;
        s.advancing=r.warm>RiftControl.RECHECK && !r.terminal;
        if (r.opened() && r.power==0 && r.outage>0 && s.advancing && r.closing==0) s.collapse=r.collapseTicks();
        s.closing=r.closing;s.mask=r.mask;s.rotation=r.rotation;s.paid=r.paid;
        return s;
    }
    /** Existing observers get one heartbeat per second. A new connection gets a snapshot immediately. */
    static void sync(World world,RiftLedger.Rift r,boolean changed){
        PulseSignal signal=null;
        r.observers.removeIf(p -> p.field_70128_L || p.field_70170_p!=world || !world.field_73010_i.contains(p) || !inRange(p,r));
        for(Object o:world.field_73010_i){
            if(!(o instanceof EntityPlayerMP))continue;
            EntityPlayerMP p=(EntityPlayerMP)o;
            if(p instanceof net.minecraftforge.common.util.FakePlayer || p.field_70128_L || !inRange(p,r))continue;
            boolean joined=r.observers.add(p);
            if((joined || r.warn) && r.opened() && r.outage>0 && !r.terminal && r.closing==0){
                String time=r.warm>RiftControl.RECHECK?"约 "+((r.collapseTicks()+19)/20)+" 秒后":"加载复核后";
                p.func_145747_a(new ChatComponentText("§c裂隙失去约束 §f["+r.x+", "+r.y+", "+r.z+"] §c持续失稳，"+time
                    +"将清空半径 "+r.projectedRadius()+" 格的球内方块，命中致死。§e恢复供能、投入锚定核心闭隙或撤离。"));
            }
            if(!joined && !changed)continue;
            if(signal==null)signal=snapshot(r);
            channel.sendTo(signal,p);
        }
    }
    private static boolean inRange(EntityPlayerMP p,RiftLedger.Rift r){
        return p.func_70092_e(r.x+.5,r.y+.5,r.z+.5)<=RANGE*RANGE;
    }
    public void toBytes(ByteBuf b){
        b.writeShort(collapse).writeByte(closing).writeByte(mask).writeByte(rotation).writeByte(paid);
        b.writeInt(dim).writeInt(x).writeInt(y).writeInt(z);
        b.writeByte(phase).writeShort(age).writeShort(progress).writeByte(flow).writeBoolean(advancing);
        ByteBufUtils.writeUTF8String(b,id);
    }
    public void fromBytes(ByteBuf b){
        collapse=b.readUnsignedShort();closing=b.readByte();mask=b.readByte();rotation=b.readByte();paid=b.readByte();
        dim=b.readInt();x=b.readInt();y=b.readInt();z=b.readInt();
        phase=b.readByte();age=b.readShort();progress=b.readShort();flow=b.readByte();advancing=b.readBoolean();
        id=ByteBufUtils.readUTF8String(b);
    }
    public static final class Receive implements IMessageHandler<PulseSignal,IMessage> {
        public IMessage onMessage(PulseSignal s,MessageContext c){PulseRenderer.accept(s);return null;}
    }
    /** Only the hit player receives a seed and clock. Neither can be supplied by a client. */
    public static final class Impact implements IMessage {
        long seed;
        int age;
        static void send(EntityPlayerMP player,long seed,int age){
            Impact packet=new Impact();
            packet.seed=seed;
            packet.age=age;
            channel.sendTo(packet,player);
        }
        @Override public void toBytes(ByteBuf b){b.writeLong(seed).writeShort(age);}
        @Override public void fromBytes(ByteBuf b){seed=b.readLong();age=b.readShort();}
        public static final class Receive implements IMessageHandler<Impact,IMessage> {
            @Override public IMessage onMessage(Impact packet,MessageContext context){
                ErosionOverlay.accept(packet);
                return null;
            }
        }
    }
}
