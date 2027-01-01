package io.github.raulmontero45.vs2port.ship;

import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.Network;
import io.github.raulmontero45.vs2port.VS2Port;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;

/**
 * Lets a new ship appear for the players at once: they hold back all changes in its chunks until everything has been sent.
 * Follows VS2's ShipAssembler, and the grace period in its EntityShipCollisionUtils.
 */
public final class NewShips {

    private static final int MAX_WAIT_TICKS = 20;
    /** Long enough for the players' games to hear that a ship is gone. */
    private static final int GONE_TICKS = 100;
    /** For this long, entities don't wait for the blocks of a new ship, because until then the old blocks hold them. */
    private static final int SPAWN_GRACE_PERIOD_TICKS = 100;
    private static final Map<Long, Integer> RECENTLY_SPAWNED = new ConcurrentHashMap<>();

    private final List<Waiting> waiting = new ArrayList<>();
    private final List<Gone> gone = new ArrayList<>();

    /** @param landing the ship that becomes blocks, or null for a new one */
    private record Waiting(WorldServer world, long[] chunks, int since, ServerShip landing, AxisAlignedBB around) { }

    /** Chunks of a ship that became blocks. */
    private record Gone(WorldServer world, long[] chunks, int until) { }

    static void markRecentlySpawned(WorldServer world, long ship) { RECENTLY_SPAWNED.put(ship, world.getMinecraftServer().getTickCounter()); }

    static boolean isInGracePeriod(long ship) { return RECENTLY_SPAWNED.containsKey(ship); }

    static void forget() { RECENTLY_SPAWNED.clear(); }

    /** Call this before the blocks move. */
    void pauseUpdates(WorldServer world, List<BlockPos> from, List<BlockPos> to) {
        Set<Long> chunks = new LinkedHashSet<>();
        for (BlockPos pos : from) chunks.add(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        for (BlockPos pos : to) chunks.add(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        pause(world, chunks, null, null);
    }

    /**
     * The same for a ship that becomes blocks. Like in Eureka's unfillShip, only the ship's own chunks wait: for the players it
     * stays as it was until the blocks are there. Then the ship goes too, which the core would tell them before the blocks.
     */
    void land(WorldServer world, List<BlockPos> from, ServerShip ship, AxisAlignedBB around) {
        Set<Long> chunks = new LinkedHashSet<>();
        for (BlockPos pos : from) chunks.add(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        // Its chunks can go a moment before the ship does, and then everyone has to wait
        RECENTLY_SPAWNED.remove(ship.getId());
        pause(world, chunks, ship, around);
    }

    /** Ships whose blocks are in the world already. */
    List<Long> landing() { return waiting.stream().filter(one -> one.landing != null).map(one -> one.landing.getId()).toList(); }

    /** It could not become blocks after all. */
    void stay(ServerShip ship) {
        waiting.removeIf(one -> {
            if (one.landing == null || one.landing.getId() != ship.getId()) return false;
            Network.sendChunkUpdates(one.world, one.chunks, true);
            return true;
        });
    }

    private void pause(WorldServer world, Set<Long> chunks, ServerShip landing, AxisAlignedBB around) {
        Waiting now = new Waiting(world, chunks.stream().mapToLong(Long::longValue).toArray(), world.getMinecraftServer().getTickCounter(), landing, around);
        waiting.add(now);
        Network.sendChunkUpdates(world, now.chunks, false);
    }

    void tick(int tick) {
        RECENTLY_SPAWNED.values().removeIf(since -> tick - since > SPAWN_GRACE_PERIOD_TICKS);
        for (Iterator<Waiting> it = waiting.iterator(); it.hasNext(); ) {
            Waiting one = it.next();
            boolean late = tick - one.since > MAX_WAIT_TICKS;
            // The changes of a landing may only be sent in the next tick
            if (!late && (!isSent(one) || one.landing != null && tick <= one.since + 1)) continue;
            if (late) VS2Port.LOGGER.debug("The chunks of a new ship were not sent in time, perhaps because nobody is near");
            it.remove();
            if (one.landing != null) {
                // The players have the blocks now, and what they stand on is the ship until it goes. The core tells them of that a
                // moment later, so its own blocks have to wait. Their games forget those with the ship
                ShipBuilder.lift(one.world, one.around);
                remove(one.landing);
                CoreManager.ships().saver().shipGone(one.world);
                gone.add(new Gone(one.world, one.chunks, tick + GONE_TICKS));
                continue;
            }
            // Once everything has been sent to the players, they can go on
            Network.sendChunkUpdates(one.world, one.chunks, true);
        }
        // For players who never knew the ship
        gone.removeIf(one -> {
            if (tick < one.until) return false;
            Network.sendChunkUpdates(one.world, one.chunks, true);
            return true;
        });
    }

    /**
     * Whether this is a block of a ship that is becoming blocks. The core must not hear that those go, or it tells the players
     * of a smaller and smaller ship, and who stands on the rest falls through. The whole ship goes soon.
     */
    boolean isLanding(WorldServer world, BlockPos pos) {
        if (waiting.isEmpty()) return false;
        Ship ship = Ships.owning(world, pos);
        if (ship == null) return false;
        for (Waiting one : waiting) if (one.landing != null && one.landing.getId() == ship.getId()) return true;
        return false;
    }

    /** Nobody is left to wait for, and these ships must not be saved, because their blocks are in the world. */
    void finish() {
        for (Waiting one : waiting) if (one.landing != null) remove(one.landing);
        waiting.clear();
        gone.clear();
    }

    private static void remove(ServerShip ship) {
        if (CoreManager.ships().getShips().getAllShips().getById(ship.getId()) != null) CoreManager.ships().delete(ship);
    }

    private static boolean isSent(Waiting one) {
        for (long chunk : one.chunks) {
            PlayerChunkMapEntry entry = one.world.getPlayerChunkMap().getEntry((int) chunk, (int) (chunk >> 32));
            if (entry == null || !entry.isSentToPlayers()) return false;
        }
        return true;
    }
}
