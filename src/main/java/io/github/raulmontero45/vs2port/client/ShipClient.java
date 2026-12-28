package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.Network;
import io.github.raulmontero45.vs2port.ship.ShipDragger;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.ShipSpot;
import java.net.SocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.internal.VsiCoreClient;
import org.valkyrienskies.core.internal.hooks.VsiPlayState;
import org.valkyrienskies.core.internal.world.VsiClientShipWorld;

/** The ships as this player's game knows them, from joining a server until leaving it. */
public final class ShipClient {

    private static VsiCoreClient core;
    private static volatile VsiClientShipWorld ships;
    /** What the server was last told about this player. */
    private static ShipSpot reported;

    private ShipClient() { }

    public static void init(VsiCoreClient vsCore) {
        core = vsCore;
        SeamlessChunksManager.init();
    }

    /** Without a connection this is a stand-in with no ships in it. */
    public static VsiClientShipWorld ships() {
        VsiClientShipWorld current = ships;
        return current != null ? current : core.getDummyShipWorldClient();
    }

    public static Iterable<ClientShip> loadedShips() { return ships().getLoadedShips(); }

    /** Called on the network thread, before the server's first packets. */
    public static void connected() {
        // VS2 also keeps its UDP connection turned off
        core.setClientUsesUDP(false);
        ships = core.newShipWorldClient();
    }

    public static void disconnected() {
        VsiClientShipWorld old = ships;
        ships = null;
        reported = null;
        if (old == null) return;
        Minecraft.getMinecraft().addScheduledTask(() -> {
            SeamlessChunksManager.cleanup();
            old.destroyWorld();
            core.getHooks().afterDisconnect();
        });
    }

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient connection = mc.getConnection();
        VsiClientShipWorld current = ships;
        if (current == null || connection == null || mc.world == null || mc.isGamePaused()) return;
        ShipControls.tick(mc);
        SocketAddress server = connection.getNetworkManager().getRemoteAddress();
        current.tickNetworking(server);
        current.postTick();
        ShipDragger.carryAll(mc.world);
        reportSpot(mc);
    }

    /** The server knows where the player is in the world, but not where on the ship, because its ships are a moment ahead. */
    private static void reportSpot(Minecraft mc) {
        Long id = ((ShipRider) mc.player).vs2port$getShip();
        Ship ship = id == null || mc.player.isRiding() ? null : ships().getAllShips().getById(id);
        if (ship == null) {
            if (reported != null) Network.reportSpot(null);
            reported = null;
            return;
        }
        ShipSpot now = ShipDragger.spot(mc.player, ship);
        if (reported != null && now.at.equals(reported.at) && now.yaw == reported.yaw && now.headYaw == reported.headYaw && ++reported.age < 20) return;
        reported = now;
        Network.reportSpot(now);
    }

    /** Where someone else stands on a ship. Null when they left it. Called on the network thread. */
    public static void onSpot(int entityId, ShipSpot spot) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            Entity entity = mc.world == null ? null : mc.world.getEntityByID(entityId);
            // Players move themselves, and what they ride
            if (entity == null || entity == mc.player || entity == mc.player.getLowestRidingEntity()) return;
            ShipRider rider = (ShipRider) entity;
            ShipSpot old = rider.vs2port$getSpot();
            if (spot == null || old != null && old.ship == spot.ship) {
                if (spot == null) rider.vs2port$setSpot(null); else old.goTo(spot, 3);
                return;
            }
            // Walk there from where it is drawn now
            Ship ship = ships().getAllShips().getById(spot.ship);
            if (ship == null) return;
            ShipSpot start = ShipDragger.spot(entity, ship);
            start.goTo(spot, 3);
            rider.vs2port$setSpot(start);
        });
    }

    /** Moves the ships smoothly between two ticks. Called before each frame. */
    public static void beforeFrame(float partialTicks) {
        SeamlessChunksManager.drainDeferredBatch();
        VsiClientShipWorld current = ships;
        if (current != null && Minecraft.getMinecraft().world != null) current.updateRenderTransforms(partialTicks);
    }

    public static VsiPlayState playState() {
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient connection = mc.getConnection();
        if (connection == null || !connection.getNetworkManager().isChannelOpen()) return VsiPlayState.CLIENT_TITLESCREEN;
        return mc.getIntegratedServer() != null ? VsiPlayState.CLIENT_SINGLEPLAYER : VsiPlayState.CLIENT_MULTIPLAYER;
    }
}
