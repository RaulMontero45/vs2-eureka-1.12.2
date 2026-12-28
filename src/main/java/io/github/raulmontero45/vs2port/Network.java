package io.github.raulmontero45.vs2port;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Carries vs-core's own packets, which this mod never looks into. Forge splits the ones that are too big. */
final class Network {

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("vs2port");

    private Network() { }

    static void register() {
        CHANNEL.registerMessage(FromServer.class, CoreMessage.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(FromClient.class, CoreMessage.class, 1, Side.SERVER);
    }

    static void sendToServer(ByteBuf data) { CHANNEL.sendToServer(new CoreMessage(data)); }

    static void sendToClient(ByteBuf data, EntityPlayerMP player) {
        // Fake players from other mods have no connection
        if (player.connection != null) CHANNEL.sendTo(new CoreMessage(data), player);
    }

    public static final class CoreMessage implements IMessage {
        private ByteBuf data;

        public CoreMessage() { }

        /** Copies, because the core may reuse its buffer before this is sent. */
        CoreMessage(ByteBuf data) { this.data = Unpooled.copiedBuffer(data); }

        @Override public void fromBytes(ByteBuf buf) { data = Unpooled.copiedBuffer(buf); }
        @Override public void toBytes(ByteBuf buf) { buf.writeBytes(data, data.readerIndex(), data.readableBytes()); }
    }

    // Both run on the network thread, like in VS2. The core sorts out the threads itself.

    public static final class FromServer implements IMessageHandler<CoreMessage, IMessage> {
        @Override
        public IMessage onMessage(CoreMessage message, MessageContext context) {
            CoreManager.core().getHooks().onReceiveClient(message.data);
            return null;
        }
    }

    public static final class FromClient implements IMessageHandler<CoreMessage, IMessage> {
        @Override
        public IMessage onMessage(CoreMessage message, MessageContext context) {
            CoreManager.receiveFromClient(message.data, context.getServerHandler().player);
            return null;
        }
    }
}
