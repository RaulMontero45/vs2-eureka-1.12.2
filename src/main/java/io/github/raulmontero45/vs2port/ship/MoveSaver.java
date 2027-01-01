package io.github.raulmontero45.vs2port.ship;

import net.minecraft.world.chunk.Chunk;
import io.github.raulmontero45.vs2port.VS2Port;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.MinecraftException;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.IChunkLoader;

/**
 * The game saves chunks and ships at different times. If it is killed in between, blocks that became a ship could be gone, or there twice.
 * So both are saved at the end of the tick in which blocks moved. In this order, the worst that a kill can do is to leave them twice.
 */
public final class MoveSaver {

    private record Chunks(Set<ChunkPos> from, Set<ChunkPos> to) { }

    private static final int RETRY_TICKS = 100;

    private final Map<WorldServer, Chunks> moved = new LinkedHashMap<>();
    private int wait;

    void moved(WorldServer world, Collection<BlockPos> from, Collection<BlockPos> to) {
        Chunks chunks = moved.computeIfAbsent(world, one -> new Chunks(new LinkedHashSet<>(), new LinkedHashSet<>()));
        for (BlockPos pos : from) chunks.from.add(new ChunkPos(pos));
        for (BlockPos pos : to) chunks.to.add(new ChunkPos(pos));
    }

    /** A landed ship is gone for good, so that it isn't there again after a kill. */
    void shipGone(WorldServer world) { moved.computeIfAbsent(world, one -> new Chunks(new LinkedHashSet<>(), new LinkedHashSet<>())); }

    /** For tests. */
    public boolean isDone() { return moved.isEmpty(); }

    void tick() {
        if (moved.isEmpty() || --wait > 0) return;
        long start = System.nanoTime();
        // Someone who turned saving off, for a backup, doesn't want this either
        moved.keySet().removeIf(world -> world.disableLevelSaving);
        if (moved.isEmpty()) return;
        boolean good = true;
        for (Map.Entry<WorldServer, Chunks> one : moved.entrySet()) good &= save(one.getKey(), one.getValue().to);
        moved.keySet().iterator().next().getMapStorage().saveAllData();
        good &= ShipSave.isSaved();
        if (!good) {
            // Where the blocks came from, they are still in the files. That must stay so until they are in their new place there
            VS2Port.LOGGER.error("Could not save the blocks that moved. Is the disk full? Trying again in {} seconds", RETRY_TICKS / 20);
            wait = RETRY_TICKS;
            return;
        }
        for (Map.Entry<WorldServer, Chunks> one : moved.entrySet()) save(one.getKey(), one.getValue().from);
        VS2Port.LOGGER.debug("Saved the moved blocks in {} ms", (System.nanoTime() - start) / 1000000);
        moved.clear();
    }

    /** The game puts chunks in a line for its file thread, where hundreds can be ahead of these. So write them here. */
    private static boolean save(WorldServer world, Set<ChunkPos> chunks) {
        IChunkLoader loader = world.getChunkProvider().chunkLoader;
        return FileErrors.without(() -> {
            for (ChunkPos pos : chunks) {
                try {
                    Chunk chunk = world.getChunk(pos.x, pos.z);
                    // Otherwise it is another mod's way of saving
                    if (!(loader instanceof ChunkFiles files)) loader.saveChunk(world, chunk);
                    else if (!files.vs2port$writeNow(world, chunk)) FileErrors.happened();
                } catch (IOException | MinecraftException | RuntimeException e) {
                    VS2Port.LOGGER.error("Could not save chunk {} {}", pos.x, pos.z, e);
                    FileErrors.happened();
                }
            }
        });
    }
}
