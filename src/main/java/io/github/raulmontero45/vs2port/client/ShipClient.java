package io.github.raulmontero45.vs2port.client;

import org.joml.Vector3d;
import org.valkyrienskies.core.internal.world.chunks.VsiTerrainUpdate;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.World;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.state.IBlockState;
import java.util.Set;
import java.util.List;
import java.util.HashSet;
import java.util.ArrayList;
import io.github.raulmontero45.vs2port.ship.WorldTerrain;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.ChangedSections;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.CoreManager;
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
    /** The camera stays dry a bit longer than the player, so that it doesn't flicker. */
    private static int dryTicks;
    private static final Set<Long> CHUNKS = new HashSet<>();
    private static final ChangedSections CHANGED = new ChangedSections();
    private static final Set<String> DIMENSIONS = new HashSet<>();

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
            CHUNKS.clear();
            CHANGED.clear();
            DIMENSIONS.clear();
            dryTicks = 0;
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
        CHANGED.send(core, CoreManager.blocks(), mc.world, current);
        current.tickNetworking(server);
        current.postTick();
        ShipDragger.carryAll(mc.world);
        if (((ShipRider) mc.player).vs2port$isSealed()) dryTicks = VS2Config.sealedAreaCameraGracePeriod;
        else if (dryTicks > 0) dryTicks--;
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

    public static boolean isCameraDry() { return dryTicks > 0; }

    /** For questions about closed rooms, which the core can only answer in dimensions it knows. */
    public static VsiClientShipWorld shipsIn(World world) {
        VsiClientShipWorld current = ships;
        if (current == null) return null;
        String dimension = ShipServer.dimensionId(world);
        if (DIMENSIONS.add(dimension)) current.addDimension(dimension, ShipServer.Y_RANGE, new Vector3d(0, -10, 0), ShipServer.SEA_LEVEL, ShipServer.ATMOSPHERE_TOP);
        return current;
    }

    /** The core looks for closed rooms on this side too, if the settings say so. */
    public static void chunkArrived(Chunk chunk) {
        if (!VS2Config.isConnectivityEnabled(true) || !CoreManager.isShipyard(chunk.x, chunk.z)) return;
        String dimension = ShipServer.dimensionId(chunk.getWorld());
        VsiClientShipWorld ships = shipsIn(chunk.getWorld());
        if (ships == null) return;
        List<VsiTerrainUpdate> updates = new ArrayList<>();
        WorldTerrain.addChunk(core, CoreManager.blocks(), chunk, updates);
        if (CHUNKS.add(ChunkPos.asLong(chunk.x, chunk.z))) ships.addTerrainUpdates(dimension, updates);
        else for (VsiTerrainUpdate update : updates) ships.forceUpdateConnectivityChunk(dimension, update.getChunkX(), update.getChunkY(), update.getChunkZ(), update);
    }

    public static void chunkLeft(int x, int z) {
        if (!CHUNKS.remove(ChunkPos.asLong(x, z))) return;
        List<VsiTerrainUpdate> updates = new ArrayList<>();
        for (int y = 0; y < WorldTerrain.SECTIONS; y++) updates.add(core.newDeleteTerrainUpdate(x, y, z));
        ships().addTerrainUpdates(ShipServer.dimensionId(Minecraft.getMinecraft().world), updates);
    }

    public static void blockChanged(World world, BlockPos pos, IBlockState before, IBlockState after) {
        if (!VS2Config.isConnectivityEnabled(true) || !CHUNKS.contains(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4))) return;
        if (CoreManager.blocks().get(before).type != CoreManager.blocks().get(after).type) CHANGED.add(pos);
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
