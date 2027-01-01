package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.VS2Port;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.joml.Vector3i;
import org.joml.Vector3ic;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.world.connectivity.ConnectionStatus;
import org.valkyrienskies.core.api.world.connectivity.SparseVoxelPosition;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;

/**
 * When a ship breaks apart, each part becomes a ship of its own. Translated from VS2's SplitHandler. Like there, it needs both
 * enableConnectivity and enableSplitting. Without splitting in the world, which VS2 also has turned off.
 */
public final class ShipSplitter {

    /** Ships that lost or got a block, and how many ticks to wait. */
    private final Map<Long, Integer> queue = new HashMap<>();
    /** VS2 forgets this too when a ship loads again. */
    private final Set<Long> disabled = ConcurrentHashMap.newKeySet();
    private final VsiServerShipWorld ships;

    ShipSplitter(VsiServerShipWorld ships) { this.ships = ships; }

    public static boolean isOn() { return VS2Config.enableConnectivity && VS2Config.enableSplitting; }

    void queue(long ship) { queue.put(ship, VS2Config.defaultSplitGraceTimer); }

    public void setEnabled(long ship, boolean enabled) {
        if (enabled) disabled.remove(ship); else disabled.add(ship);
    }

    void tick(Map<String, WorldTerrain> worlds) {
        if (queue.isEmpty()) return;
        List<Long> due = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : queue.entrySet()) {
            if (entry.getValue() <= 0) due.add(entry.getKey()); else entry.setValue(entry.getValue() - 1);
        }
        for (long id : due) {
            queue.remove(id);
            ServerShip ship = ships.getLoadedShips().getById(id);
            WorldTerrain terrain = ship == null ? null : worlds.get(ship.getChunkClaimDimension());
            if (terrain != null) split(terrain.world, ship, null);
        }
    }

    /** @param after hears about every new ship; may be null */
    public void split(WorldServer world, ServerShip ship, Consumer<ServerShip> after) {
        if (!isOn() || disabled.contains(ship.getId()) || ships.getLoadedShips().getById(ship.getId()) == null) return;
        String dimension = ShipServer.dimensionId(world);
        // One block of each part
        Set<BlockPos> parts = new HashSet<>();
        for (Vector3ic pos : ships.getAllSolidComponentsFromClaim(dimension, ship.getChunkClaim())) parts.add(new BlockPos(pos.x(), pos.y(), pos.z()));
        parts.removeIf(pos -> ships.isIsolatedSolid(pos.getX(), pos.getY(), pos.getZ(), dimension) != ConnectionStatus.DISCONNECTED);

        // The largest part stays this ship
        BlockPos largest = null;
        long size = -1;
        for (BlockPos pos : parts) {
            long here = ships.getSolidComponentSize(pos.getX(), pos.getY(), pos.getZ(), dimension);
            if (here <= size) continue;
            largest = pos;
            size = here;
        }
        if (largest == null) return;
        List<BlockPos> separate = new ArrayList<>();
        for (BlockPos pos : parts) {
            if (pos.equals(largest) || connected(largest, pos, dimension) != ConnectionStatus.DISCONNECTED) continue;
            if (separate.stream().noneMatch(other -> connected(other, pos, dimension) == ConnectionStatus.CONNECTED)) separate.add(pos);
        }
        if (separate.isEmpty()) return;

        // First find all blocks, because making a ship changes what is connected
        List<Set<BlockPos>> all = new ArrayList<>();
        for (BlockPos start : separate) {
            Set<BlockPos> blocks = new HashSet<>();
            for (SparseVoxelPosition voxel : ships.indexSolidComponentVoxels(start.getX(), start.getY(), start.getZ(), dimension)) {
                for (Vector3i pos : voxel.getContaining()) blocks.add(new BlockPos(pos.x, pos.y, pos.z));
            }
            if (!blocks.isEmpty()) all.add(blocks);
        }
        boolean wasEnabled = disabled.add(ship.getId());
        try {
            for (Set<BlockPos> blocks : all) {
                ServerShip part;
                try {
                    part = ShipBuilder.build(ships, world, blocks);
                } catch (IllegalArgumentException e) {
                    // It stays with the old ship
                    VS2Port.LOGGER.warn("A part of ship {} could not break off: {}", ship.getId(), e.getMessage());
                    continue;
                }
                if (part == null) continue;
                VS2Port.LOGGER.info("Ship {} broke apart, {} blocks of it are now ship {}", ship.getId(), blocks.size(), part.getId());
                ShipApi.shipSplit(world, ship, part, blocks);
                if (after != null) after.accept(part);
            }
        } finally {
            if (wasEnabled) disabled.remove(ship.getId());
        }
    }

    private ConnectionStatus connected(BlockPos a, BlockPos b, String dimension) {
        return ships.isConnectedBySolid(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ(), dimension);
    }

    void forget(long ship) {
        queue.remove(ship);
        disabled.remove(ship);
    }
}
