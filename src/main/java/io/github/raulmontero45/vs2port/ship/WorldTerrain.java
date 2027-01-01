package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.api.WingBlock;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.ships.Wing;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import io.github.raulmontero45.vs2port.mixin.PlayerChunkMapInvoker;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.world.chunks.VsiTerrainUpdate;

/** Keeps the core's copy of one world's blocks in step with the chunks the game has loaded. */
public final class WorldTerrain {

    public static final int SECTIONS = 16;
    /** Ground chunks sent per tick. Many load at once when a world opens, and that must not freeze the game. */
    private static final int GROUND_CHUNKS_PER_TICK = 48;

    final WorldServer world;
    /** Only used when the settings ask for closed rooms. */
    final ChangedSections changed = new ChangedSections();
    private final VsiCore core;
    private final BlockPhysics blocks;
    private final Set<Long> known = new HashSet<>();
    private final Set<Long> waiting = new LinkedHashSet<>();
    private final Set<Long> gone = new LinkedHashSet<>();
    /** Ship chunks that the core has just been told about. */
    final Set<ChunkPos> shipChunks = new HashSet<>();
    /** Places where a wing came or went. */
    final Set<BlockPos> wings = new HashSet<>();
    /** Ship chunks that the core wants loaded. */
    private final Set<Long> wanted = new HashSet<>();
    /** Those diagonal to a ship's chunks. In VS2, the game keeps everything around forced chunks loaded, so that blocks can look there. */
    private final Set<Long> corners = new HashSet<>();

    WorldTerrain(VsiCore core, BlockPhysics blocks, WorldServer world) {
        this.core = core;
        this.blocks = blocks;
        this.world = world;
        // The game may load chunks around the spawn point before it announces the world
        for (Chunk chunk : world.getChunkProvider().getLoadedChunks()) chunkLoaded(chunk.x, chunk.z);
    }

    boolean knows(int x, int z) { return known.contains(ChunkPos.asLong(x, z)); }

    void chunkLoaded(int x, int z) {
        waiting.add(ChunkPos.asLong(x, z));
    }

    void chunkUnloaded(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        waiting.remove(key);
        if (known.remove(key)) gone.add(key);
    }

    void want(int x, int z) {
        if (wanted.add(ChunkPos.asLong(x, z))) updateCorners(x, z);
    }

    void unwant(int x, int z) {
        if (!wanted.remove(ChunkPos.asLong(x, z))) return;
        updateCorners(x, z);
        if (!corners.contains(ChunkPos.asLong(x, z))) unload(x, z);
    }

    private void updateCorners(int x, int z) {
        updateCorner(x, z);
        updateCorner(x - 1, z);
        updateCorner(x + 1, z);
        updateCorner(x, z - 1);
        updateCorner(x, z + 1);
    }

    /** The core wants the four chunks beside each one with blocks, so a corner is where two of those meet. */
    private void updateCorner(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        int beside = (isWanted(x - 1, z) ? 1 : 0) + (isWanted(x + 1, z) ? 1 : 0) + (isWanted(x, z - 1) ? 1 : 0) + (isWanted(x, z + 1) ? 1 : 0);
        if (!wanted.contains(key) && beside >= 2) corners.add(key);
        else if (corners.remove(key) && !wanted.contains(key)) unload(x, z);
    }

    private boolean isWanted(int x, int z) { return wanted.contains(ChunkPos.asLong(x, z)); }

    private void unload(int x, int z) {
        Chunk chunk = world.getChunkProvider().loadedChunks.get(ChunkPos.asLong(x, z));
        if (chunk != null) world.getChunkProvider().queueUnload(chunk);
    }

    /** From now on the game itself sends the player this chunk and everything that changes in it. */
    void show(int x, int z, EntityPlayerMP player) {
        // The player may have changed dimension since the core asked for this
        if (player.world != world || player.hasDisconnected()) return;
        PlayerChunkMapEntry entry = ((PlayerChunkMapInvoker) world.getPlayerChunkMap()).vs2port$getOrCreateEntry(x, z);
        if (!entry.containsPlayer(player)) entry.addPlayer(player);
    }

    void hide(int x, int z, EntityPlayerMP player) {
        PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(x, z);
        if (entry == null) return;
        entry.removePlayer(player);
        // The player's game forgets the item frames there with the chunk. Despite its name, this updates who sees them
        if (entry.getChunk() != null) world.getEntityTracker().sendLeashedEntitiesInChunk(player, entry.getChunk());
    }

    /** The game only cleans up the chunks around a player who leaves, not those of ships. */
    void hideFrom(EntityPlayerMP player) {
        for (long key : wanted) hide(x(key), z(key), player);
    }

    void replace(EntityPlayerMP before, EntityPlayerMP now) {
        for (long key : wanted) {
            PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(x(key), z(key));
            if (entry == null || !entry.containsPlayer(before)) continue;
            hide(x(key), z(key), before);
            show(x(key), z(key), now);
        }
    }

    /** What changed since the last call. */
    List<VsiTerrainUpdate> collectUpdates() {
        List<VsiTerrainUpdate> updates = new ArrayList<>();
        // The game doesn't know that ship chunks are in use, so it may have unloaded some
        for (Set<Long> some : List.of(wanted, corners)) for (long key : some) {
            if (!known.contains(key)) world.getChunkProvider().provideChunk(x(key), z(key));
        }

        for (long key : gone) {
            for (int y = 0; y < SECTIONS; y++) updates.add(core.newDeleteTerrainUpdate(x(key), y, z(key)));
        }
        gone.clear();

        // Not getLoadedChunk, because that cancels a planned unload
        Long2ObjectMap<Chunk> loaded = world.getChunkProvider().loadedChunks;
        int ground = 0;
        for (Iterator<Long> it = waiting.iterator(); it.hasNext(); ) {
            long key = it.next();
            if (!core.isChunkInShipyard(x(key), z(key)) && ++ground > GROUND_CHUNKS_PER_TICK) continue;
            it.remove();
            Chunk chunk = loaded.get(key);
            if (chunk == null) continue;
            known.add(key);
            addChunk(core, blocks, chunk, updates);
            if (core.isChunkInShipyard(x(key), z(key))) findWings(chunk);
        }
        return updates;
    }

    private void findWings(Chunk chunk) {
        shipChunks.add(new ChunkPos(chunk.x, chunk.z));
        for (ExtendedBlockStorage storage : chunk.getBlockStorageArray()) {
            if (storage == Chunk.NULL_BLOCK_STORAGE || storage.isEmpty()) continue;
            for (int i = 0; i < 4096; i++) {
                if (storage.get(i & 15, i >> 8, i >> 4 & 15).getBlock() instanceof WingBlock) {
                    wings.add(new BlockPos((chunk.x << 4) + (i & 15), storage.getYLocation() + (i >> 8), (chunk.z << 4) + (i >> 4 & 15)));
                }
            }
        }
    }

    /** Tells the core about wings, once it has loaded their ship. */
    void updateWings(VsiServerShipWorld ships) {
        wings.removeIf(pos -> {
            Ship owner = Ships.owning(world, pos);
            if (owner == null) return true;
            LoadedServerShip ship = ships.getLoadedShips().getById(owner.getId());
            if (ship == null || ship.getWingManager() == null) return false;
            IBlockState state = world.getBlockState(pos);
            Wing wing = state.getBlock() instanceof WingBlock block ? block.getWing(world, pos, state) : null;
            ship.getWingManager().setWing(ship.getWingManager().getFirstWingGroupId(), pos.getX(), pos.getY(), pos.getZ(), wing);
            return true;
        });
    }

    /** All blocks of this chunk. */
    public static void addChunk(VsiCore core, BlockPhysics blocks, Chunk chunk, List<VsiTerrainUpdate> updates) {
        for (int section = 0; section < SECTIONS; section++) updates.add(section(core, blocks, chunk, section));
    }

    static VsiTerrainUpdate section(VsiCore core, BlockPhysics blocks, Chunk chunk, int section) {
        ExtendedBlockStorage storage = chunk.getBlockStorageArray()[section];
        if (storage == Chunk.NULL_BLOCK_STORAGE || storage.isEmpty()) return core.newEmptyVoxelShapeUpdate(chunk.x, section, chunk.z, true);
        VsiTerrainUpdate.Builder builder = core.newDenseTerrainUpdateBuilder(chunk.x, section, chunk.z);
        for (int x = 0; x < 16; x++)
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    builder.addBlock(x, y, z, blocks.get(storage.get(x, y, z)).type);
        return builder.build();
    }

    private static int x(long key) { return (int) key; }
    private static int z(long key) { return (int) (key >> 32); }
}
