package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.BlockNames;
import io.github.raulmontero45.vs2port.Guard;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.AssemblyListener;
import io.github.raulmontero45.vs2port.api.CopyableBlock;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.valkyrienskies.core.api.ships.Ship;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.joml.primitives.AABBdc;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.impl.game.ships.ShipDataCommon;
import org.valkyrienskies.core.internal.ships.VsiServerShip;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;

/** Turns blocks into a ship, by moving them to the far-away place where that ship's blocks are kept, and back. */
public final class ShipBuilder {

    /** For everything between two corners, which could be a mistake that takes a whole hill along. */
    public static final int MAX_SIDE = 64;
    /** For chosen blocks. The place where a ship's blocks are kept is much larger. */
    public static final int MAX_LENGTH = 512;
    private static final int HALF_REGION = 256;
    private static final int HALF_CHUNK = 8;

    /** The world whose blocks are being moved right now. */
    private static World moving;

    private ShipBuilder() { }

    /** Light waits until all blocks are in place. */
    public static boolean isMoving(World world) { return moving == world; }

    /** Everything solid between the two corners, both included, becomes one ship. Returns null if there is nothing. */
    public static ServerShip build(VsiServerShipWorld ships, WorldServer world, BlockPos a, BlockPos b) {
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.max(0, Math.min(a.getY(), b.getY())), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.min(255, Math.max(a.getY(), b.getY())), Math.max(a.getZ(), b.getZ()));
        BlockPos size = max.subtract(min);
        checkSize(size, MAX_SIDE);
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(min, max)) {
            IBlockState state = world.getBlockState(pos);
            if (!world.isAirBlock(pos) && !state.getMaterial().isLiquid()) blocks.add(pos.toImmutable());
        }
        return build(ships, world, blocks);
    }

    /** VS2's assemble_blacklist. These never become part of a ship. */
    private static final Set<Block> NEVER = Set.of(Blocks.BEDROCK, Blocks.BARRIER, Blocks.END_GATEWAY, Blocks.END_PORTAL, Blocks.END_PORTAL_FRAME,
        Blocks.COMMAND_BLOCK, Blocks.CHAIN_COMMAND_BLOCK, Blocks.REPEATING_COMMAND_BLOCK, Blocks.STRUCTURE_BLOCK, Blocks.STRUCTURE_VOID);

    public static ServerShip build(VsiServerShipWorld ships, WorldServer world, Collection<BlockPos> wanted) { return build(ships, world, wanted, 1, 0); }

    /**
     * These blocks become one ship, except for air and what VS2 forbids. They may be part of another ship, and then the new one
     * keeps its place, angle and speed. Translated from VS2's assembleToShip. Returns null if nothing is left.
     *
     * @param scale how large it is, compared to where the blocks come from, but at least minScale
     */
    public static ServerShip build(VsiServerShipWorld ships, WorldServer world, Collection<BlockPos> wanted, double scale, double minScale) {
        ServerShip source = null;
        boolean first = true;
        Set<BlockPos> unique = new LinkedHashSet<>();
        BlockPos min = null;
        BlockPos max = null;
        for (BlockPos pos : wanted) {
            ServerShip owner = CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4) ? (ServerShip) Ships.owning(world, pos) : null;
            if (first) source = owner;
            else if (source != owner && (source == null || owner == null)) throw new IllegalArgumentException("Cannot assemble between ship and world!");
            else if (source != owner && source.getId() != owner.getId()) throw new IllegalArgumentException("Cannot assemble something between two ships!");
            first = false;
            if (world.isAirBlock(pos) || NEVER.contains(world.getBlockState(pos).getBlock()) || BlockNames.has(VS2Config.assembleBlacklist, world.getBlockState(pos).getBlock())) continue;
            unique.add(pos.toImmutable());
            min = min == null ? pos : new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
            max = max == null ? pos : new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
            // A position that changes later must not change the corners
            min = min.toImmutable();
            max = max.toImmutable();
        }
        if (unique.isEmpty()) return null;
        BlockPos size = max.subtract(min);
        checkSize(size, MAX_LENGTH);
        List<BlockPos> blocks = new ArrayList<>(unique);

        BlockPos middle = min.add(size.getX() / 2, size.getY() / 2, size.getZ() / 2);
        double newScale = Math.max(minScale, scale * (source == null ? 1 : source.getTransform().getShipToWorldScaling().x()));
        Vector3d start = new Vector3d(middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5);
        if (source != null) source.getShipToWorld().transformPosition(start);
        ServerShip ship = ships.createNewShipAtBlock(new Vector3i((int) Math.floor(start.x), (int) Math.floor(start.y), (int) Math.floor(start.z)),
            false, newScale, ShipServer.dimensionId(world));
        Vector3i home = home(ship);
        BlockPos offset = new BlockPos(home.x, home.y, home.z).subtract(middle);
        List<BlockPos> targets = new ArrayList<>();
        for (BlockPos pos : blocks) targets.add(pos.add(offset));
        NewShips.markRecentlySpawned(world, ship.getId());
        CoreManager.ships().newShips().pauseUpdates(world, blocks, targets);
        // Hold it until it is complete and in its place, like VS2
        ship.setStatic(true);
        clear(world, targets);
        Runnable moved;
        try {
            moved = move(world, blocks, targets, Rotation.NONE, source, ship);
        } catch (Throwable e) {
            // Everything is where it was, so there is no ship
            CoreManager.ships().delete(ship);
            throw e;
        }
        // The core places a ship by its center of mass, which only now is known. Without this, the ship would jump to its light side
        Vector3d center = new Vector3d(ship.getInertiaData().getCenterOfMass());
        if (center.isFinite()) {
            Vector3d place = new Vector3d(center).sub(offset.getX(), offset.getY(), offset.getZ());
            if (source != null) source.getShipToWorld().transformPosition(place);
            ((VsiServerShip) ship).unsafeSetKinematics(CoreManager.core().newBodyKinematics(
                source == null ? new Vector3d() : new Vector3d(source.getVelocity()), source == null ? new Vector3d() : new Vector3d(source.getAngularVelocity()),
                CoreManager.core().newBodyTransform(place, source == null ? new Quaterniond() : new Quaterniond(source.getTransform().getShipToWorldRotation()),
                    new Vector3d(newScale), center)));
        }
        forgetOldPlace(ship);
        ship.setStatic(false);
        moved.run();
        return ship;
    }

    /** A new ship of one block, which appears with its center at this place, among the blocks of the other ship if there is one. Returns where it is kept. */
    public static BlockPos buildAt(VsiServerShipWorld ships, WorldServer world, IBlockState block, Vector3d center, Ship on) {
        Vector3d place = on == null ? new Vector3d(center) : on.getShipToWorld().transformPosition(new Vector3d(center));
        ServerShip ship = ships.createNewShipAtBlock(new Vector3i((int) Math.floor(place.x), (int) Math.floor(place.y), (int) Math.floor(place.z)), false, 1, ShipServer.dimensionId(world));
        NewShips.markRecentlySpawned(world, ship.getId());
        Vector3i home = home(ship);
        BlockPos pos = new BlockPos(home.x, home.y, home.z);
        clear(world, List.of(pos));
        // Jolt keeps a ship still for good if it had no blocks at first
        ship.setStatic(true);
        world.setBlockState(pos, block);
        // The core holds a ship still until it knows all chunks around its blocks, and only asks for them when a player is near
        ship.getActiveChunksSet().forEach((x, z) -> world.getChunk(x, z));
        ((VsiServerShip) ship).unsafeSetKinematics(CoreManager.core().newBodyKinematics(
            on == null ? new Vector3d() : new Vector3d(on.getVelocity()), on == null ? new Vector3d() : new Vector3d(on.getAngularVelocity()),
            CoreManager.core().newBodyTransform(place, on == null ? new Quaterniond() : new Quaterniond(on.getTransform().getShipToWorldRotation()),
                new Vector3d(1), new Vector3d(ship.getInertiaData().getCenterOfMass()))));
        forgetOldPlace(ship);
        ship.setStatic(false);
        return pos;
    }

    /**
     * Where the middle of a new ship goes. The middle of its place is exactly where four of the game's region files meet, and every ship would
     * need all four. Half a region further, one file is enough for a ship of up to 512 blocks. The same for chunks: a small ship only needs
     * one when it is in the middle of it, and the game does much for every chunk, such as looking for places for mobs.
     */
    public static Vector3i home(ServerShip ship) {
        return ship.getChunkClaim().getCenterBlockCoordinates(ShipServer.Y_RANGE, new Vector3i()).add(HALF_REGION + HALF_CHUNK, 0, HALF_REGION + HALF_CHUNK);
    }

    /**
     * The core made the ship for the middle of its place. Whoever stands on it is carried by the difference to the tick before, which would be the
     * way from there to {@link #home}.
     */
    private static void forgetOldPlace(ServerShip ship) {
        if (ship instanceof ShipDataCommon data) data.updatePrevTickShipTransform();
        else VS2Port.LOGGER.error("The core's ships are not what this version expects: {}", ship.getClass());
    }

    private static void checkSize(BlockPos size, int most) {
        if (Math.max(size.getX(), Math.max(size.getY(), size.getZ())) < most) return;
        throw new IllegalArgumentException("A ship can be at most " + most + " blocks long on each side");
    }

    /**
     * Turns the ship back into blocks where it is, at the nearest quarter turn. Like Eureka's unfillShip, except that it
     * refuses to replace blocks that are in the way. Returns how many blocks there were.
     */
    public static int land(ShipServer server, WorldServer world, ServerShip ship) {
        Quaterniondc rotation = ship.getTransform().getShipToWorldRotation();
        if (rotation.transform(new Vector3d(0, 1, 0)).y < Math.cos(Math.PI / 4)) throw new IllegalArgumentException("The ship is tilted too far");
        Vector3d south = rotation.transform(new Vector3d(0, 0, 1));
        int quarters = Math.floorMod(Math.round(Math.atan2(south.x, south.z) / (Math.PI / 2)), 4);
        Rotation turn = new Rotation[] {Rotation.NONE, Rotation.COUNTERCLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.CLOCKWISE_90}[quarters];

        List<BlockPos> blocks = new ArrayList<>();
        ship.getActiveChunksSet().forEach((chunkX, chunkZ) -> {
            for (ExtendedBlockStorage storage : world.getChunk(chunkX, chunkZ).getBlockStorageArray()) {
                if (storage == Chunk.NULL_BLOCK_STORAGE || storage.isEmpty()) continue;
                for (int i = 0; i < 4096; i++) {
                    if (storage.get(i & 15, i >> 8, i >> 4 & 15).getMaterial() == Material.AIR) continue;
                    blocks.add(new BlockPos((chunkX << 4) + (i & 15), storage.getYLocation() + (i >> 8), (chunkZ << 4) + (i >> 4 & 15)));
                }
            }
        });
        if (server.incomplete.contains(ship.getId())) throw new IllegalArgumentException("Some of the ship's blocks could not be loaded, see the log. Open the world again first");
        if (blocks.isEmpty()) throw new IllegalArgumentException("The ship has no blocks");

        // Round only one block's place and count the others from there, or rounding could tear the ship apart
        BlockPos first = blocks.get(0);
        Vector3d place = new Vector3d(first.getX() + 0.5, first.getY() + 0.5, first.getZ() + 0.5).sub(ship.getTransform().getPositionInShip())
            .rotateY(quarters * Math.PI / 2).add(ship.getTransform().getPositionInWorld());
        BlockPos firstTarget = new BlockPos(place.x, place.y, place.z);
        List<BlockPos> targets = new ArrayList<>();
        int blocked = 0;
        BlockPos example = null;
        for (BlockPos pos : blocks) {
            BlockPos target = firstTarget.add(pos.subtract(first).rotate(turn));
            targets.add(target);
            if (world.isOutsideBuildHeight(target)) throw new IllegalArgumentException("Part of the ship is above or below the world");
            if (world.getBlockState(target).getMaterial().isReplaceable()) continue;
            blocked++;
            example = target;
        }
        if (blocked > 0) {
            throw new IllegalArgumentException(blocked + (blocked == 1 ? " block is" : " blocks are") + " in the way, for example at "
                + example.getX() + " " + example.getY() + " " + example.getZ());
        }

        AABBdc box = ship.getWorldAABB();
        AxisAlignedBB around = new AxisAlignedBB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).grow(2);
        // Hold it, because without blocks it weighs nothing
        boolean wasStatic = ship.isStatic();
        ship.setStatic(true);
        server.newShips().land(world, blocks, ship, around);
        Runnable moved;
        try {
            moved = move(world, blocks, targets, turn, ship, null);
        } catch (Throwable e) {
            server.newShips().stay(ship);
            ship.setStatic(wasStatic);
            throw e;
        }
        // The core removes the empty ship by itself, so tell the players about the new blocks before it can
        Set<ChunkPos> chunks = new LinkedHashSet<>();
        for (BlockPos to : targets) chunks.add(new ChunkPos(to));
        for (ChunkPos pos : chunks) {
            PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(pos.x, pos.z);
            if (entry != null) entry.update();
        }
        server.getDrivers().remove(ship.getId());
        // Not later, because the core may remove the empty ship at any time
        ShipyardEntities.leaveAll(world, ship);
        // The chunks that now have them must be saved before the ship's
        List<BlockPos> left = new ArrayList<>();
        for (Entity entity : world.getEntitiesWithinAABB(Entity.class, around)) left.add(new BlockPos(entity));
        server.saver().moved(world, List.of(), left);
        lift(world, around);
        moved.run();
        return blocks.size();
    }

    /** Translated from VS2's deleteShip. Without deleteBlocks, they stay behind where no one can reach them. */
    public static void delete(ShipServer server, WorldServer world, ServerShip ship, boolean deleteBlocks, boolean dropBlocks) {
        AABBic box = ship.getShipAABB();
        server.getSplitter().setEnabled(ship.getId(), false);
        // Nobody can reach them there anymore, and who rides them would end up there too
        ShipyardEntities.leaveAll(world, ship);
        if (deleteBlocks && box != null) {
            for (BlockPos pos : BlockPos.getAllInBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (world.isAirBlock(pos)) continue;
                if (dropBlocks) world.destroyBlock(pos, true); else world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            }
        }
        // It may be gone already, because it has no blocks
        if (server.getShips().getAllShips().getById(ship.getId()) != null) server.delete(ship);
    }

    /** The blocks may have moved by half a block, into whoever stood there. */
    static void lift(WorldServer world, AxisAlignedBB around) {
        for (Entity entity : world.getEntitiesWithinAABB(EntityLivingBase.class, around)) {
            double up = 0;
            while (up < 2 && !world.getCollisionBoxes(entity, entity.getEntityBoundingBox().offset(0, up, 0)).isEmpty()) up += 0.25;
            if (up > 0) entity.setPositionAndUpdate(entity.posX, entity.posY + up, entity.posZ);
        }
    }

    private static Vector3d corner(List<BlockPos> blocks, boolean max) {
        Vector3d found = new Vector3d(blocks.get(0).getX(), blocks.get(0).getY(), blocks.get(0).getZ());
        for (BlockPos pos : blocks) {
            Vector3d one = new Vector3d(pos.getX(), pos.getY(), pos.getZ());
            if (max) found.max(one); else found.min(one);
        }
        return found;
    }

    private static Vector3d middle(Vector3d min, Vector3d max) { return new Vector3d(min).add(max).add(1, 1, 1).div(2); }

    /** Returns what to do once the ship is ready. */
    private static Runnable move(WorldServer world, List<BlockPos> blocks, List<BlockPos> targets, Rotation turn, ServerShip from, ServerShip to) {
        List<IBlockState> states = new ArrayList<>();
        for (BlockPos pos : blocks) states.add(world.getBlockState(pos));
        Vector3d min = corner(blocks, false);
        Vector3d max = corner(blocks, true);
        CopyableBlock.Centers centers = new CopyableBlock.Centers(middle(min, max), middle(corner(targets, false), corner(targets, true)));
        long fromId = from == null ? -1 : from.getId();
        Map<String, NBTTagCompound> shared = new HashMap<>();
        for (AssemblyListener listener : ShipApi.assemblyListeners()) listener.beforeCopy(world, min, max, centers.before(), from, new LinkedHashSet<>(blocks), shared);
        // All that other mods can refuse comes first, while nothing has moved yet
        List<NBTTagCompound> contents = new ArrayList<>();
        List<TileEntity> copies = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos old = blocks.get(i);
            try {
                TileEntity tile = world.getTileEntity(old);
                boolean copyable = states.get(i).getBlock() instanceof CopyableBlock;
                NBTTagCompound data = null;
                if (copyable) {
                    data = ((CopyableBlock) states.get(i).getBlock()).onCopy(world, old, states.get(i), tile, from == null ? List.of() : List.of(from), Map.of(fromId, centers.before()));
                }
                if (data == null && tile != null) data = tile.writeToNBT(new NBTTagCompound());
                if (data != null && tile != null) setPlace(data, targets.get(i));
                TileEntity copy = tile == null || copyable ? null : TileEntity.create(world, data);
                if (tile != null && !copyable && copy == null) throw new IllegalStateException("The game could not make the block's contents again");
                contents.add(data);
                copies.add(copy);
            } catch (RuntimeException | LinkageError e) {
                throw refusal(old, states.get(i), e);
            }
        }
        for (AssemblyListener listener : ShipApi.assemblyListeners()) listener.beforePaste(world, from, to, centers, shared);
        List<IBlockState> before = new ArrayList<>();
        boolean capturing = world.captureBlockSnapshots;
        boolean restoring = world.restoringBlockSnapshots;
        int captured = world.capturedBlockSnapshots.size();
        // These two stop blocks from reacting to being moved: a torch would check its wall, a shulker box would drop itself
        world.captureBlockSnapshots = true;
        world.restoringBlockSnapshots = true;
        long start = System.nanoTime();
        moving = world;
        try {
            // Copy everything before removing anything, so that nothing loses what it is attached to halfway
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos now = targets.get(i);
                try {
                    boolean hasTile = world.getTileEntity(blocks.get(i)) != null;
                    IBlockState state = states.get(i).withRotation(turn);
                    before.add(world.getBlockState(now));
                    world.getChunk(now).setBlockState(now, state);
                    TileEntity copy = copies.get(i);
                    if (state.getBlock() instanceof CopyableBlock block) {
                        block.onPaste(world, now, state, Map.of(fromId, to == null ? -1L : to.getId()), Map.of(fromId, centers), contents.get(i));
                        if (hasTile && contents.get(i) != null) {
                            setPlace(contents.get(i), now);
                            copy = TileEntity.create(world, contents.get(i));
                        }
                    }
                    if (copy == null) continue;
                    copy.rotate(turn);
                    world.setTileEntity(now, copy);
                } catch (Throwable e) {
                    for (int k = 0; k < before.size(); k++) replace(world, targets.get(k), before.get(k));
                    if (e instanceof RuntimeException || e instanceof LinkageError) throw refusal(blocks.get(i), states.get(i), e);
                    throw e;
                }
            }
            // From here on it has happened, and no error may stop it halfway. Without its contents, an old chest has nothing to spill
            for (BlockPos old : blocks) removeTile(world, old);
            for (BlockPos old : blocks) replace(world, old, Blocks.AIR.getDefaultState());
        } finally {
            moving = null;
            world.captureBlockSnapshots = capturing;
            world.restoringBlockSnapshots = restoring;
            // Otherwise a protection mod that refuses the next block also brings these back
            while (world.capturedBlockSnapshots.size() > captured) world.capturedBlockSnapshots.remove(world.capturedBlockSnapshots.size() - 1);
        }
        CoreManager.ships().saver().moved(world, blocks, targets);
        Guard.run(ShipLight.class, () -> ShipLight.update(world, blocks, targets));
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos old = blocks.get(i);
            IBlockState was = states.get(i);
            Guard.run(was.getBlock(), () -> world.notifyBlockUpdate(old, was, Blocks.AIR.getDefaultState(), 3));
            Guard.run(was.getBlock(), () -> world.notifyNeighborsRespectDebug(old, Blocks.AIR, true));
        }
        for (BlockPos now : targets) {
            IBlockState state = world.getBlockState(now);
            Guard.run(state.getBlock(), () -> world.notifyBlockUpdate(now, Blocks.AIR.getDefaultState(), state, 3));
            Guard.run(state.getBlock(), () -> world.notifyNeighborsRespectDebug(now, state.getBlock(), true));
        }
        VS2Port.LOGGER.info("Moved {} blocks in {} ms", blocks.size(), (System.nanoTime() - start) / 1000000);
        return () -> {
            for (AssemblyListener listener : ShipApi.assemblyListeners()) Guard.run(listener, () -> listener.afterPaste(world, from, to, centers, shared));
        };
    }

    private static void setPlace(NBTTagCompound data, BlockPos pos) {
        data.setInteger("x", pos.getX());
        data.setInteger("y", pos.getY());
        data.setInteger("z", pos.getZ());
    }

    private static IllegalArgumentException refusal(BlockPos pos, IBlockState state, Throwable why) {
        VS2Port.LOGGER.error("{} at {} can't be moved", state, pos, why);
        return new IllegalArgumentException("The block " + state.getBlock().getLocalizedName() + " at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " can't be moved, see the log");
    }

    /** Also if it fails while it goes. */
    private static void removeTile(WorldServer world, BlockPos pos) {
        Map<BlockPos, TileEntity> tiles = world.getChunk(pos).getTileEntityMap();
        TileEntity tile = world.getTileEntity(pos);
        if (tile == null) return;
        Guard.run(tile, () -> world.removeTileEntity(pos));
        tiles.remove(pos);
    }

    /** Whatever the old block thinks of it. */
    private static void replace(WorldServer world, BlockPos pos, IBlockState state) {
        removeTile(world, pos);
        Chunk chunk = world.getChunk(pos);
        Guard.run(world.getBlockState(pos).getBlock(), () -> chunk.setBlockState(pos, state));
        if (world.getBlockState(pos) == state) return;
        ExtendedBlockStorage storage = chunk.getBlockStorageArray()[pos.getY() >> 4];
        if (storage == Chunk.NULL_BLOCK_STORAGE) return;
        IBlockState old = storage.get(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
        storage.set(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
        chunk.markDirty();
        CoreManager.blockChanged(world, pos, old, state);
    }

    /**
     * Blocks can be left here by a game that was killed after it saved them and before it saved their ship. Nobody can reach those, and the
     * core would think they were always part of the new ship. It has not read these chunks yet, so it needn't know.
     */
    private static void clear(WorldServer world, Collection<BlockPos> targets) {
        Set<ChunkPos> chunks = new LinkedHashSet<>();
        for (BlockPos pos : targets) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) chunks.add(new ChunkPos((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z));
        }
        // What was saved of a long ship can also be farther away, but still in the region where all ships of this place go
        ChunkPos first = chunks.iterator().next();
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) {
            ChunkPos pos = new ChunkPos((first.x & ~31) + x, (first.z & ~31) + z);
            if (CoreManager.isShipyard(pos.x, pos.z) && world.getChunkProvider().isChunkGeneratedAt(pos.x, pos.z)) chunks.add(pos);
        }
        for (ChunkPos pos : chunks) {
            if (!CoreManager.isShipyard(pos.x, pos.z)) continue;
            Chunk chunk = world.getChunk(pos.x, pos.z);
            boolean found = false;
            for (ExtendedBlockStorage storage : chunk.getBlockStorageArray()) found |= storage != Chunk.NULL_BLOCK_STORAGE && !storage.isEmpty();
            if (!found) continue;
            VS2Port.LOGGER.warn("Removing blocks without a ship from chunk {} {}", pos.x, pos.z);
            for (BlockPos tile : new ArrayList<>(chunk.getTileEntityMap().keySet())) world.removeTileEntity(tile);
            for (var entities : chunk.getEntityLists()) for (Entity entity : entities) if (!(entity instanceof net.minecraft.entity.player.EntityPlayer)) entity.setDead();
            java.util.Arrays.fill(chunk.getBlockStorageArray(), Chunk.NULL_BLOCK_STORAGE);
            chunk.generateSkylightMap();
            chunk.markDirty();
        }
    }
}
