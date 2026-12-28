package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.mixin.ChunkInvoker;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Sky light after many blocks moved at once, like VS2's initSkyLightForShip: the chunks already have the shadow of each
 * column, then light spreads into the shadows once, from everywhere it can. The game itself would check every height of
 * every column again for each block, down to the void, which takes many seconds for a large ship.
 */
final class ShipLight {

    private final WorldServer world;
    private final ArrayDeque<BlockPos> bright = new ArrayDeque<>();

    private ShipLight(WorldServer world) { this.world = world; }

    static void update(WorldServer world, List<BlockPos> blocks, List<BlockPos> targets) {
        Set<ChunkPos> chunks = new LinkedHashSet<>();
        Set<BlockPos> columns = new LinkedHashSet<>();
        for (List<BlockPos> some : List.of(blocks, targets)) for (BlockPos pos : some) {
            chunks.add(new ChunkPos(pos));
            columns.add(new BlockPos(pos.getX(), 0, pos.getZ()));
        }
        // Light only spreads where the chunks around are loaded. In the world they are, except at the edge of what players see
        for (ChunkPos pos : chunks) if (CoreManager.isShipyard(pos.x, pos.z)) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) world.getChunk(pos.x + x, pos.z + z);
        if (world.provider.hasSkyLight()) {
            for (ChunkPos pos : chunks) if (!CoreManager.isShipyard(pos.x, pos.z)) fillGaps(world.getChunk(pos.x, pos.z));
            new ShipLight(world).spread(columns);
            // Where blocks went away it only got brighter, and below a ship in the shipyard is a void that nobody sees. So that is done
            for (BlockPos column : columns) {
                ((ChunkInvoker) world.getChunk(column)).vs2port$getSkylightColumns()[(column.getX() & 15) + (column.getZ() & 15) * 16] = false;
            }
            // But blocks in the world can also make places darker, which the game finds. That is fast when the light is there already
            Set<BlockPos> darker = new LinkedHashSet<>();
            for (BlockPos pos : targets) if (!CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4)) darker.add(new BlockPos(pos.getX(), 0, pos.getZ()));
            Set<ChunkPos> check = new LinkedHashSet<>();
            for (BlockPos column : darker) {
                ((ChunkInvoker) world.getChunk(column)).vs2port$getSkylightColumns()[(column.getX() & 15) + (column.getZ() & 15) * 16] = true;
                check.add(new ChunkPos(column));
            }
            for (ChunkPos pos : check) ((ChunkInvoker) world.getChunk(pos.x, pos.z)).vs2port$recheckGaps(false);
        }
        for (BlockPos pos : blocks) world.checkLight(pos);
        for (BlockPos pos : targets) world.checkLight(pos);
    }

    /** Without storage, the air below a ship stays dark. */
    private static void fillGaps(Chunk chunk) {
        ExtendedBlockStorage[] storages = chunk.getBlockStorageArray();
        for (int i = chunk.getTopFilledSegment() >> 4; i >= 0; i--) {
            if (storages[i] != Chunk.NULL_BLOCK_STORAGE) continue;
            storages[i] = new ExtendedBlockStorage(i << 4, true);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 16; y++) {
                if ((i << 4) + y >= chunk.getHeightValue(x, z)) storages[i].setSkyLight(x, y, z, 15);
            }
        }
    }

    private void spread(Set<BlockPos> columns) {
        for (BlockPos column : columns) {
            for (ExtendedBlockStorage storage : world.getChunk(column).getBlockStorageArray()) {
                if (storage == Chunk.NULL_BLOCK_STORAGE) continue;
                for (int y = 0; y < 16; y++) {
                    BlockPos pos = column.up(storage.getYLocation() + y);
                    int light = light(pos);
                    int lost = -1;
                    boolean gives = false;
                    for (EnumFacing side : EnumFacing.VALUES) {
                        BlockPos other = pos.offset(side);
                        int there = light(other);
                        if (there > light + 1) {
                            if (lost < 0) lost = lost(pos);
                            if (there - lost > light) bright.add(other);
                        } else if (light > there + 1) gives = true;
                    }
                    if (gives) bright.add(pos);
                }
            }
        }
        BlockPos from;
        while ((from = bright.poll()) != null) {
            int light = light(from);
            if (light < 2) continue;
            for (EnumFacing side : EnumFacing.VALUES) {
                BlockPos to = from.offset(side);
                if (to.getY() < 0 || to.getY() > 255) continue;
                int before = light(to);
                if (light - 1 <= before) continue;
                Chunk chunk = loaded(to);
                if (chunk == null) continue;
                int now = light - lost(to);
                if (now <= before || chunk.getBlockStorageArray()[to.getY() >> 4] == Chunk.NULL_BLOCK_STORAGE) continue;
                chunk.setLightFor(EnumSkyBlock.SKY, to, now);
                bright.add(to);
            }
        }
    }

    private int light(BlockPos pos) {
        if (pos.getY() > 255) return 15;
        Chunk chunk = pos.getY() < 0 ? null : loaded(pos);
        return chunk == null ? 0 : chunk.getLightFor(EnumSkyBlock.SKY, pos);
    }

    private Chunk loaded(BlockPos pos) { return world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4); }

    private int lost(BlockPos pos) { return Math.max(1, world.getBlockState(pos).getLightOpacity(world, pos)); }
}
