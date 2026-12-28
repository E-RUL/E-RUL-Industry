package com.erul.industry.nac;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

public final class DispatchState implements IMessage {
    private static SimpleNetworkWrapper channel;
    int dim,x,y,z,flags;
    int[] layout;
    static void init(){
        channel=NetworkRegistry.INSTANCE.newSimpleChannel("erul.dispatch");
        channel.registerMessage(Receiver.class,DispatchState.class,0,Side.CLIENT);
    }
    static void send(DispatchTile d){
        DispatchState p=new DispatchState();
        p.dim=d.func_145831_w().field_73011_w.field_76574_g;
        p.x=d.field_145851_c;p.y=d.field_145848_d;p.z=d.field_145849_e;
        p.flags=d.display;p.layout=d.goldLayout;
        channel.sendToAllAround(p,new NetworkRegistry.TargetPoint(p.dim,p.x,p.y,p.z,160));
    }
    public void toBytes(ByteBuf b){
        b.writeInt(dim).writeInt(x).writeInt(y).writeInt(z).writeInt(flags).writeInt(layout.length);
        for(int v:layout)b.writeInt(v);
    }
    public void fromBytes(ByteBuf b){
        dim=b.readInt();x=b.readInt();y=b.readInt();z=b.readInt();flags=b.readInt();
        int n=b.readInt();
        if(n<0 || n!=b.readableBytes()/4 || n>32768)throw new IllegalArgumentException("NAC layout size");
        layout=new int[n];for(int i=0;i<n;i++)layout[i]=b.readInt();
    }
    public static final class Receiver implements IMessageHandler<DispatchState,IMessage>{
        public IMessage onMessage(DispatchState p,MessageContext ctx){DispatchView.inbox.add(p);return null;}
    }
}
