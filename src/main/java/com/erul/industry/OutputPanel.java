package com.erul.industry;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.tileentity.TileEntity;

/** Only hatches accepted by a formed industrial structure get its client skin. */
public final class OutputPanel implements IMessage {
    int dim,x,y,z,expiry;
    boolean attached;
    public OutputPanel() {}
    private OutputPanel(TileEntity t, boolean state) {
        dim=t.func_145831_w().field_73011_w.field_76574_g;
        x=t.field_145851_c; y=t.field_145848_d; z=t.field_145849_e; attached=state;
    }
    private static void send(TileEntity t, boolean state) {
        if (t.func_145831_w()==null || t.func_145831_w().field_72995_K) return;
        OutputPanel p=new OutputPanel(t,state);
        PulseSignal.channel.sendToAllAround(p,new NetworkRegistry.TargetPoint(p.dim,p.x,p.y,p.z,160));
    }
    static void update(MegaIndustry m, boolean formed) {
        Set<TileEntity> old=m.panelPorts;
        Set<TileEntity> current=new HashSet<>();
        if (formed) for (TileEntity t : m.essentiaOutputs) {
            if (!t.func_145837_r() && EssentiaWorks.mess(t)) current.add(t);
        }
        for (TileEntity t : old) if (!current.contains(t)) send(t,false);
        old.clear();
        for (TileEntity t : current) { old.add(t); send(t,true); }
    }
    public void toBytes(ByteBuf b) { b.writeInt(dim).writeInt(x).writeInt(y).writeInt(z).writeBoolean(attached); }
    public void fromBytes(ByteBuf b) { dim=b.readInt(); x=b.readInt(); y=b.readInt(); z=b.readInt(); attached=b.readBoolean(); }
    public static final class Receive implements IMessageHandler<OutputPanel,IMessage> {
        public IMessage onMessage(OutputPanel p,MessageContext c) { OutputSkin.queue.add(p); return null; }
    }
}
