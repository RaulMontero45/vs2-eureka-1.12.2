package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;

/**
 * Looks at each ship of an opened world once, when its blocks are loaded. After a crash, or when a mod was removed, its blocks can be others
 * than what the core and addons remember.
 */
final class ShipCheck {

    private static final int EVERY_TICKS = 10;

    private final Set<Long> left = new HashSet<>();
    private int ticks;

    ShipCheck(VsiServerShipWorld ships) { for (ServerShip ship : ships.getAllShips()) left.add(ship.getId()); }

    void tick(ShipServer server, Map<String, WorldTerrain> worlds) {
        if (left.isEmpty() || ++ticks % EVERY_TICKS != 0) return;
        VsiServerShipWorld ships = server.getShips();
        for (long id : Set.copyOf(left)) {
            ServerShip ship = ships.getAllShips().getById(id);
            if (ship == null) {
                left.remove(id);
                continue;
            }
            WorldTerrain terrain = worlds.get(ship.getChunkClaimDimension());
            if (terrain == null || ships.getLoadedShips().getById(id) == null) continue;
            Set<ChunkPos> chunks = new HashSet<>();
            ship.getActiveChunksSet().forEach((x, z) -> chunks.add(new ChunkPos(x, z)));
            if (!chunks.stream().allMatch(pos -> terrain.knows(pos.x, pos.z))) continue;
            left.remove(id);
            check(server, terrain.world, ship, chunks);
        }
    }

    private static void check(ShipServer server, WorldServer world, ServerShip ship, Set<ChunkPos> chunks) {
        Map<IBlockState, Integer> blocks = new HashMap<>();
        for (ChunkPos pos : chunks) {
            for (ExtendedBlockStorage storage : world.getChunk(pos.x, pos.z).getBlockStorageArray()) {
                if (storage == Chunk.NULL_BLOCK_STORAGE || storage.isEmpty()) continue;
                for (int i = 0; i < 4096; i++) {
                    IBlockState state = storage.get(i & 15, i >> 8, i >> 4 & 15);
                    if (state.getMaterial() != Material.AIR) blocks.merge(state, 1, Integer::sum);
                }
            }
        }
        if (blocks.isEmpty()) {
            VS2Port.LOGGER.warn("Ship {} has no blocks, so it is removed", ship.getId());
            server.delete(ship);
            return;
        }
        double weight = 0;
        for (Map.Entry<IBlockState, Integer> one : blocks.entrySet()) weight += CoreManager.blocks().get(one.getKey()).mass * one.getValue();
        double known = ship.getInertiaData().getMass();
        if (!(Math.abs(weight - known) <= 1 + weight / 1000)) {
            VS2Port.LOGGER.warn("Ship {} weighs {} kg, but its blocks weigh {} kg, so it is weighed again", ship.getId(), known, weight);
            weighAgain(server.getShips(), world, ship);
        }
        ShipApi.shipLoaded(world, ship, blocks);
    }

    /** Takes all blocks away from the core and gives them back. */
    static boolean weighAgain(VsiServerShipWorld ships, WorldServer world, ServerShip ship) {
        AABBic box = ship.getShipAABB();
        if (box == null || ships.getLoadedShips().getById(ship.getId()) == null) return false;
        boolean wasStatic = ship.isStatic();
        ship.setStatic(true);
        String dimension = ShipServer.dimensionId(world);
        BlockPhysics blocks = CoreManager.blocks();
        BlockPhysics.Info air = blocks.get(Blocks.AIR.getDefaultState());
        for (int pass = 0; pass < 2; pass++) {
            for (BlockPos pos : BlockPos.getAllInBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                BlockPhysics.Info real = blocks.get(world.getBlockState(pos));
                if (real.type == air.type) continue;
                if (pass == 0) ships.onSetBlock(pos.getX(), pos.getY(), pos.getZ(), dimension, real.type, air.type, 0, 0);
                else ships.onSetBlock(pos.getX(), pos.getY(), pos.getZ(), dimension, air.type, real.type, 0, real.mass);
            }
            // At a weight of zero, the core also forgets where the middle was
            if (pass == 0) ships.onSetBlock(box.minX(), box.minY(), box.minZ(), dimension, air.type, air.type, ship.getInertiaData().getMass(), 0);
        }
        ship.setStatic(wasStatic);
        return true;
    }
}
