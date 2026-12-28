package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.api.ShipDriver;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.valkyrienskies.core.api.ships.Ship;

/** Carries vs-core's own packets, which this mod never looks into, and the keys pressed while steering. Forge splits big packets. */
public final class Network {

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("vs2port");

    private Network() { }

    static void register() {
        CHANNEL.registerMessage(FromServer.class, CoreMessage.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(FromClient.class, CoreMessage.class, 1, Side.SERVER);
        CHANNEL.registerMessage(KeysFromClient.class, Keys.class, 2, Side.SERVER);
    }

    public static void sendKeys(int forward, int left, int up, boolean sprint, boolean cruise) {
        CHANNEL.sendToServer(new Keys(forward, left, up, sprint, cruise));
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

    public static final class Keys implements IMessage {
        private int forward;
        private int left;
        private int up;
        private boolean sprint;
        private boolean cruise;

        public Keys() { }

        Keys(int forward, int left, int up, boolean sprint, boolean cruise) {
            this.forward = forward;
            this.left = left;
            this.up = up;
            this.sprint = sprint;
            this.cruise = cruise;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            // Never trust a client to stay between -1 and 1
            forward = Integer.signum(buf.readByte());
            left = Integer.signum(buf.readByte());
            up = Integer.signum(buf.readByte());
            sprint = buf.readBoolean();
            cruise = buf.readBoolean();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(forward).writeByte(left).writeByte(up).writeBoolean(sprint).writeBoolean(cruise);
        }
    }

    public static final class KeysFromClient implements IMessageHandler<Keys, IMessage> {
        @Override
        public IMessage onMessage(Keys message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                // Only whoever sits there may steer
                ShipServer ships = CoreManager.ships();
                if (!(player.getRidingEntity() instanceof ShipSeat) || ships == null) return;
                ShipSeat seat = (ShipSeat) player.getRidingEntity();
                Ship ship = seat.getShip();
                if (ship != null) ships.getDrivers().put(ship.getId(), new ShipDriver(player, seat.getAhead(), message.forward, message.left, message.up, message.sprint, message.cruise));
            });
            return null;
        }
    }

    // These run on the network thread, like in VS2. The core sorts out the threads itself.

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
