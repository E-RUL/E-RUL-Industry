package com.erul.industry;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import java.util.concurrent.ArrayBlockingQueue;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;

/** Menus exchange only the visible page. Both sides consume the messages on their game thread. */
public class JingweiMessage implements IMessage {
    static final ArrayBlockingQueue<JingweiMessage> views = new ArrayBlockingQueue<>(16);
    private static SimpleNetworkWrapper channel;
    int window;
    NBTTagCompound data;

    static void register() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("erul.jingwei");
        channel.registerMessage(Receive.class, JingweiMessage.class, 0, Side.CLIENT);
        channel.registerMessage(Submit.class, Edit.class, 1, Side.SERVER);
    }
    static void render(EntityPlayerMP player, int window, NBTTagCompound data) {
        JingweiMessage message = new JingweiMessage();
        message.window = window;
        message.data = data;
        channel.sendTo(message, player);
    }
    static void edit(int window, NBTTagCompound data) {
        Edit edit = new Edit();
        edit.window = window;
        edit.data = data;
        channel.sendToServer(edit);
    }
    @Override public void toBytes(ByteBuf buf) {
        buf.writeInt(window);
        buf.writeBytes(CompressedStreamTools.func_74798_a(data));
    }
    @Override public void fromBytes(ByteBuf buf) {
        window = buf.readInt();
        int limit = this instanceof Edit ? 32768 : 1048576;
        if (buf.readableBytes() > limit) return;
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        data = CompressedStreamTools.func_152457_a(bytes, new NBTSizeTracker(limit * 4L));
    }
    public static final class Edit extends JingweiMessage {}
    public static final class Receive implements IMessageHandler<JingweiMessage, IMessage> {
        @Override public IMessage onMessage(JingweiMessage message, MessageContext context) {
            if (message.data != null && !views.offer(message)) {
                views.poll();
                views.offer(message);
            }
            return null;
        }
    }
    public static final class Submit implements IMessageHandler<Edit, IMessage> {
        @Override public IMessage onMessage(Edit message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().field_147369_b;
            Container menu = player.field_71070_bA;
            if (message.data != null && menu instanceof JingweiMenu && menu.field_75152_c == message.window) {
                ((JingweiMenu) menu).edits.offer(message.data);
            }
            return null;
        }
    }
}
