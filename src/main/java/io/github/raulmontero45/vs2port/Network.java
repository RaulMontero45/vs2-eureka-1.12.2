package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.api.ShipDriver;
import io.github.raulmontero45.vs2port.client.SeamlessChunksManager;
import io.github.raulmontero45.vs2port.client.ShipClient;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import io.github.raulmontero45.vs2port.ship.ShipSpot;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;

/** Carries vs-core's own packets, which this mod never looks into, and the keys pressed while steering. Forge splits big packets. */
public final class Network {

    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("vs2port");

    private Network() { }

    static void register() {
        CHANNEL.registerMessage(FromServer.class, CoreMessage.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(FromClient.class, CoreMessage.class, 1, Side.SERVER);
        CHANNEL.registerMessage(KeysFromClient.class, Keys.class, 2, Side.SERVER);
        CHANNEL.registerMessage(SpotFromServer.class, Spot.class, 3, Side.CLIENT);
        CHANNEL.registerMessage(SpotFromClient.class, Spot.class, 4, Side.SERVER);
        CHANNEL.registerMessage(ChunkUpdatesFromServer.class, ChunkUpdates.class, 5, Side.CLIENT);
    }

    public static void sendKeys(int forward, int left, int up, boolean sprint, boolean cruise) {
        CHANNEL.sendToServer(new Keys(forward, left, up, sprint, cruise));
    }

    /** To everyone who sees the entity, but not to itself. Null when it left its ship. */
    public static void sendSpot(Entity entity, ShipSpot spot) { CHANNEL.sendToAllTracking(new Spot(entity.getEntityId(), spot), entity); }

    /** Where this player stands. Null when they left their ship. */
    public static void reportSpot(ShipSpot spot) { CHANNEL.sendToServer(new Spot(0, spot)); }

    /** Everyone in this world holds back changes in these chunks, or stops doing that. */
    public static void sendChunkUpdates(World world, long[] chunks, boolean restart) {
        CHANNEL.sendToDimension(new ChunkUpdates(chunks, restart), world.provider.getDimension());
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
            // Right here in the network thread, like VS2, without waiting for the server's tick
            ShipServer ships = CoreManager.ships();
            // Only whoever sits there may steer
            if (ships == null || !(player.getRidingEntity() instanceof ShipSeat seat)) return null;
            Ship ship = seat.getShip();
            if (ship == null) return null;
            ShipDriver before = ships.getDrivers().get(ship.getId());
            int cruises = before == null ? 0 : before.cruises();
            if (message.cruise && (before == null || !before.cruise())) cruises++;
            ShipDriver driver = new ShipDriver(player, seat.getAhead(), message.forward, message.left, message.up, message.sprint, message.cruise, cruises);
            ships.getDrivers().put(ship.getId(), driver);
            // The player may have left the seat just now
            if (player.getRidingEntity() != seat) ships.getDrivers().remove(ship.getId(), driver);
            return null;
        }
    }

    public static final class Spot implements IMessage {
        private int entity;
        private ShipSpot spot;

        public Spot() { }

        Spot(int entity, ShipSpot spot) {
            this.entity = entity;
            this.spot = spot;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            entity = buf.readInt();
            if (buf.readBoolean()) {
                spot = new ShipSpot(buf.readLong(), new Vector3d(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readFloat());
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(entity).writeBoolean(spot != null);
            if (spot != null) buf.writeLong(spot.ship).writeDouble(spot.at.x).writeDouble(spot.at.y).writeDouble(spot.at.z).writeFloat(spot.yaw).writeFloat(spot.headYaw);
        }
    }

    public static final class SpotFromServer implements IMessageHandler<Spot, IMessage> {
        @Override
        public IMessage onMessage(Spot message, MessageContext context) {
            ShipClient.onSpot(message.entity, message.spot);
            return null;
        }
    }

    public static final class SpotFromClient implements IMessageHandler<Spot, IMessage> {
        @Override
        public IMessage onMessage(Spot message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                ShipSpot spot = message.spot;
                if (spot != null) {
                    Ship ship = ShipApi.ship(player.world, spot.ship);
                    // Never trust a client: others must not see this player where they aren't. Ships can be some ticks apart
                    if (ship == null || !spot.at.isFinite() || !Float.isFinite(spot.yaw) || !Float.isFinite(spot.headYaw) || !(ship.getShipToWorld().transformPosition(new Vector3d(spot.at))
                        .distance(player.posX, player.posY, player.posZ) < 16)) spot = null;
                }
                ((ShipRider) player).vs2port$setReported(spot);
            });
            return null;
        }
    }

    /** VS2's PacketStopChunkUpdates and PacketRestartChunkUpdates. */
    public static final class ChunkUpdates implements IMessage {
        private long[] chunks;
        private boolean restart;

        public ChunkUpdates() { }

        ChunkUpdates(long[] chunks, boolean restart) {
            this.chunks = chunks;
            this.restart = restart;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            restart = buf.readBoolean();
            chunks = new long[buf.readableBytes() / 8];
            for (int i = 0; i < chunks.length; i++) chunks[i] = buf.readLong();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(restart);
            for (long chunk : chunks) buf.writeLong(chunk);
        }
    }

    public static final class ChunkUpdatesFromServer implements IMessageHandler<ChunkUpdates, IMessage> {
        @Override
        public IMessage onMessage(ChunkUpdates message, MessageContext context) {
            if (message.restart) SeamlessChunksManager.restartUpdates(message.chunks); else SeamlessChunksManager.stopUpdates(message.chunks);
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
