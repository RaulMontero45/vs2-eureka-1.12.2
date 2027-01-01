package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.Ships;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.properties.ChunkClaim;

/**
 * Holds back changes of blocks, so that a new ship shows all at once and nobody falls through it. Translated from VS2's
 * class with the same name. Different here: everything runs on the client's own thread, and one frame
 * handles all that was held back, because VS2's limit of 5 milliseconds per frame could split a big ship in two.
 */
public final class SeamlessChunksManager {

    private static final Map<ChunkClaim, Queue<Packet<?>>> SHIP_QUEUED_UPDATES = new HashMap<>();
    private static final Long2ObjectOpenHashMap<Queue<Packet<?>>> QUEUED_UPDATES = new Long2ObjectOpenHashMap<>();
    /** Handled before the next frame, when the ship itself has arrived too. */
    private static final Queue<Packet<?>> DEFERRED_DISPATCH = new ArrayDeque<>();
    private static final LongOpenHashSet STALLED_CHUNKS = new LongOpenHashSet();

    private static final List<Restart> RESTARTS = new ArrayList<>();
    private static final long MAX_WAIT_NANOS = 2_000_000_000L;

    /** Landing moves the blocks by at most half a block. */
    private static final double MAX_LIFT = 0.6;

    private record Restart(long[] chunks, long since) { }

    private SeamlessChunksManager() { }

    static void init() {
        CoreManager.core().getShipLoadEventClient().on(event -> onShipLoad(event.getShip()));
        CoreManager.core().getShipUnloadEventClient().on(event -> {
            long ship = event.getShip().getId();
            ChunkClaim claim = event.getShip().getChunkClaim();
            Minecraft.getMinecraft().addScheduledTask(() -> {
                forget(claim);
                onShipUnload(ship);
            });
        });
    }

    /** What still waited for a ship that is gone would wait forever. */
    private static void forget(ChunkClaim claim) {
        SHIP_QUEUED_UPDATES.remove(claim);
        STALLED_CHUNKS.removeIf((long chunk) -> claim.contains((int) chunk, (int) (chunk >> 32)));
        QUEUED_UPDATES.keySet().removeIf((long chunk) -> claim.contains((int) chunk, (int) (chunk >> 32)));
    }

    /**
     * When the ship became blocks, those may be a little higher than it was. This game version lets a player fall through a
     * block that they are already inside of, even by a hair, so lift them out.
     */
    private static void onShipUnload(long ship) {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player == null || player.isRiding() || player.noClip || !Long.valueOf(ship).equals(((ShipRider) player).vs2port$getShip())) return;
        AxisAlignedBB box = player.getEntityBoundingBox();
        double up = 0;
        for (AxisAlignedBB block : player.world.getCollisionBoxes(player, box)) up = Math.max(up, block.maxY - box.minY);
        if (up <= 0 || up > MAX_LIFT || !player.world.getCollisionBoxes(player, box.offset(0, up, 0)).isEmpty()) return;
        player.setPosition(player.posX, player.posY + up, player.posZ);
    }

    /** Called on the network thread. The game's own packets wait in the same line, so the order stays. */
    public static void stopUpdates(long[] chunks) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            for (long chunk : chunks) STALLED_CHUNKS.add(chunk);
        });
    }

    /** Called on the network thread. */
    public static void restartUpdates(long[] chunks) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            RESTARTS.add(new Restart(chunks, System.nanoTime()));
        });
    }

    /** In this game version the blocks can arrive a moment before the ship itself. Then the old blocks have to stay a bit longer. */
    private static boolean isShipMissing(Restart restart) {
        if (System.nanoTime() - restart.since > MAX_WAIT_NANOS) return false;
        for (long chunk : restart.chunks) if (isOfUnknownShip((int) chunk, (int) (chunk >> 32))) return true;
        return false;
    }

    private static boolean isOfUnknownShip(int chunkX, int chunkZ) {
        return CoreManager.isShipyard(chunkX, chunkZ) && Ships.owning(Minecraft.getMinecraft().world, new BlockPos(chunkX << 4, 0, chunkZ << 4)) == null;
    }

    private static void onShipLoad(ClientShip ship) {
        ChunkClaim claim = ship.getChunkClaim();
        Minecraft.getMinecraft().addScheduledTask(() -> defer(SHIP_QUEUED_UPDATES.remove(claim)));
    }

    private static void defer(Queue<Packet<?>> packets) { if (packets != null) DEFERRED_DISPATCH.addAll(packets); }

    /** Called before each frame. */
    @SuppressWarnings("unchecked")
    static void drainDeferredBatch() {
        NetHandlerPlayClient connection = Minecraft.getMinecraft().getConnection();
        if (connection == null || Minecraft.getMinecraft().world == null) return;
        RESTARTS.removeIf(restart -> {
            if (isShipMissing(restart)) return false;
            for (long chunk : restart.chunks) STALLED_CHUNKS.remove(chunk);
            for (long chunk : restart.chunks) defer(QUEUED_UPDATES.remove(chunk));
            return true;
        });
        // This asks queue() again, in case they have to wait for something else too
        for (Packet<?> packet; (packet = DEFERRED_DISPATCH.poll()) != null; ) ((Packet<INetHandlerPlayClient>) packet).processPacket(connection);
    }

    /** Also when the player changes the dimension, because then the message to go on never arrives. */
    static void cleanup() {
        STALLED_CHUNKS.clear();
        QUEUED_UPDATES.clear();
        SHIP_QUEUED_UPDATES.clear();
        DEFERRED_DISPATCH.clear();
        RESTARTS.clear();
    }

    /** Whether the packet has to wait. Then it will be handled later. */
    public static boolean queue(int chunkX, int chunkZ, Packet<?> packet) {
        if (Minecraft.getMinecraft().world == null) return false;
        // The chunk is in the shipyard, but we don't know what ship
        if (isOfUnknownShip(chunkX, chunkZ)) {
            SHIP_QUEUED_UPDATES.computeIfAbsent(CoreManager.core().newChunkClaimFromChunkPos(chunkX, chunkZ), claim -> new ArrayDeque<>()).add(packet);
            return true;
        }
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (!STALLED_CHUNKS.contains(key)) return false;
        QUEUED_UPDATES.computeIfAbsent(key, chunk -> new ArrayDeque<>()).add(packet);
        return true;
    }
}
