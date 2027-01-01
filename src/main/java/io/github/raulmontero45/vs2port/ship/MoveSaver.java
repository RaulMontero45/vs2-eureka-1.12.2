package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.mixin.AnvilChunkLoaderAccessor;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.nbt.NBTTagCompound;
import java.util.concurrent.locks.LockSupport;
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

    private static final int MAX_TRIES = 200;

    private final Map<WorldServer, Chunks> moved = new LinkedHashMap<>();

    void moved(WorldServer world, Collection<BlockPos> from, Collection<BlockPos> to) {
        Chunks chunks = moved.computeIfAbsent(world, one -> new Chunks(new LinkedHashSet<>(), new LinkedHashSet<>()));
        for (BlockPos pos : from) chunks.from.add(new ChunkPos(pos));
        for (BlockPos pos : to) chunks.to.add(new ChunkPos(pos));
    }

    /** A landed ship is gone for good, so that it isn't there again after a kill. */
    void shipGone(WorldServer world) { moved.computeIfAbsent(world, one -> new Chunks(new LinkedHashSet<>(), new LinkedHashSet<>())); }

    void tick() {
        if (moved.isEmpty()) return;
        long start = System.nanoTime();
        // Someone who turned saving off, for a backup, doesn't want this either
        moved.keySet().removeIf(world -> world.disableLevelSaving);
        moved.forEach((world, chunks) -> save(world, chunks.to));
        moved.keySet().stream().findFirst().ifPresent(world -> world.getMapStorage().saveAllData());
        moved.forEach((world, chunks) -> save(world, chunks.from));
        if (!moved.isEmpty()) VS2Port.LOGGER.debug("Saved the moved blocks in {} ms", (System.nanoTime() - start) / 1000000);
        moved.clear();
    }

    private static void save(WorldServer world, Set<ChunkPos> chunks) {
        for (ChunkPos pos : chunks) {
            try {
                save(world, world.getChunk(pos.x, pos.z), pos);
            } catch (IOException | MinecraftException | RuntimeException e) {
                VS2Port.LOGGER.error("Could not save chunk {} {}", pos.x, pos.z, e);
            }
        }
    }

    /** The game puts chunks in a line for its file thread, where hundreds can be ahead of this one. So take it out and write it here. */
    private static void save(WorldServer world, Chunk chunk, ChunkPos pos) throws IOException, MinecraftException {
        IChunkLoader loader = world.getChunkProvider().chunkLoader;
        for (int i = 0; i < MAX_TRIES; i++) {
            loader.saveChunk(world, chunk);
            // Another mod's way of saving
            if (!(loader instanceof AnvilChunkLoaderAccessor files)) return;
            NBTTagCompound data = files.vs2port$getWaiting().remove(pos);
            if (data != null) {
                files.vs2port$write(pos, data);
                return;
            }
            // While the file thread writes an older one, the game drops the new one
            LockSupport.parkNanos(1_000_000);
        }
        VS2Port.LOGGER.warn("Chunk {} {} is saved later, because the disk is slow", pos.x, pos.z);
    }
}
