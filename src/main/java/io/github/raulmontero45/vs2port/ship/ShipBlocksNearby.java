package io.github.raulmontero45.vs2port.ship;

import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.chunk.Chunk;
import org.joml.Vector3d;
import org.joml.Intersectiond;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import org.joml.primitives.AABBic;
import io.github.raulmontero45.vs2port.CoreManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4dc;
import org.joml.primitives.AABBd;
import org.valkyrienskies.core.api.ships.Ship;

/** Lets the game look for blocks and entities on both ships and the world. From VS2's VSGameUtils and MixinEntity. */
public final class ShipBlocksNearby {

    private ShipBlocksNearby() { }

    /** The same place as each ship around it sees it. VS2's transformToNearbyShipsAndWorld, for places in the world. */
    public static List<Vec3d> toNearbyShips(World world, double x, double y, double z, double radius) {
        List<Vec3d> found = null;
        for (Ship ship : Ships.touching(world, new AxisAlignedBB(x, y, z, x, y, z).grow(radius))) {
            if (found == null) found = new ArrayList<>();
            found.add(Ships.transform(ship.getWorldToShip(), new Vec3d(x, y, z)));
        }
        return found == null ? Collections.emptyList() : found;
    }

    /** A block's place as the world and all other ships around it see it, for fire that spreads. VS2's transformToNearbyShipsAndWorld. */
    public static List<BlockPos> across(World world, BlockPos pos, double radius) {
        Ship own = Ships.owning(world, pos);
        Vec3d at = own == null ? new Vec3d(pos) : Ships.transform(own.getShipToWorld(), new Vec3d(pos));
        List<BlockPos> found = new ArrayList<>();
        // Not where the ground is not loaded, because looking at it would load it
        if (own != null && world.isAreaLoaded(new BlockPos(at), 2)) found.add(new BlockPos(at));
        for (Vec3d other : toNearbyShips(world, at.x, at.y, at.z, radius)) {
            BlockPos there = new BlockPos(other);
            if (own == null || Ships.owning(world, there) != own) found.add(there);
        }
        return found;
    }

    /** The ship block at this place in the world, or the one below it, in the case of fences. Null if there is none. */
    public static BlockPos standingOn(World world, double x, double y, double z) {
        for (Vec3d at : toNearbyShips(world, x, y, z, 0.5)) {
            BlockPos pos = new BlockPos(at);
            if (world.getBlockState(pos).getMaterial() != Material.AIR) return pos;
        }
        for (Vec3d at : toNearbyShips(world, x, y - 1, z, 0.5)) {
            BlockPos pos = new BlockPos(at);
            if (world.getBlockState(pos).getMaterial() != Material.AIR) return pos;
        }
        return null;
    }

    /** Whether it is true for this box among the blocks of any ship there. */
    public static boolean anyShip(World world, AxisAlignedBB box, Predicate<AxisAlignedBB> question) {
        for (Ship ship : Ships.touching(world, box)) if (question.test(transform(box, ship.getWorldToShip()))) return true;
        return false;
    }

    /** VS2's transformAabbToWorld: the box itself, unless it is among the blocks of a ship. */
    public static AxisAlignedBB toWorld(World world, AxisAlignedBB box) {
        double x = (box.minX + box.maxX) / 2;
        double z = (box.minZ + box.maxZ) / 2;
        if (!CoreManager.isShipyard(MathHelper.floor(x) >> 4, MathHelper.floor(z) >> 4)) return box;
        Ship ship = Ships.owning(world, new BlockPos(x, 0, z));
        return ship == null ? box : transform(box, ship.getShipToWorld());
    }

    /** Such as one from the world to where ship blocks are kept. Searching it would take forever. From VS2's BugFixUtil. */
    public static boolean isTooBig(AxisAlignedBB box) { return (box.maxX - box.minX) * (box.maxY - box.minY) * (box.maxZ - box.minZ) > 100_000_000; }

    /** Whether a box among the ship's blocks and one in the world touch, at the angle of the ship. From VS2's MixinBlockItem. */
    public static boolean overlaps(AxisAlignedBB onShip, Ship ship, AxisAlignedBB inWorld) {
        Matrix4dc turn = ship.getShipToWorld();
        // Leaves out the scale on purpose
        Vector3d x = new Vector3d(turn.m00(), turn.m01(), turn.m02()).normalize();
        Vector3d y = new Vector3d(turn.m10(), turn.m11(), turn.m12()).normalize();
        Vector3d z = new Vector3d(turn.m20(), turn.m21(), turn.m22()).normalize();
        AABBd a = Ships.toJoml(onShip);
        AABBd b = Ships.toJoml(inWorld);
        return Intersectiond.testObOb(turn.transformPosition(a.center(new Vector3d())), x, y, z, a.getSize(new Vector3d()).mul(0.5),
            b.center(new Vector3d()), new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 1), b.getSize(new Vector3d()).mul(0.5));
    }

    static AxisAlignedBB transform(AxisAlignedBB box, Matrix4dc matrix) {
        AABBd moved = Ships.toJoml(box).transform(matrix);
        return new AxisAlignedBB(moved.minX, moved.minY, moved.minZ, moved.maxX, moved.maxY, moved.maxZ);
    }

    /** Pressure plates, cactuses, cobwebs and so on notice who touches them. */
    public static void touchBlocks(Entity entity) {
        World world = entity.world;
        for (Ship ship : Ships.touching(world, entity.getEntityBoundingBox())) {
            AxisAlignedBB box = transform(entity.getEntityBoundingBox(), ship.getWorldToShip());
            BlockPos from = new BlockPos(box.minX + 0.001, box.minY + 0.001, box.minZ + 0.001);
            BlockPos to = new BlockPos(box.maxX - 0.001, box.maxY - 0.001, box.maxZ - 0.001);
            if (!world.isAreaLoaded(from, to)) continue;
            for (BlockPos pos : BlockPos.getAllInBox(from, to)) {
                IBlockState state = world.getBlockState(pos);
                state.getBlock().onEntityCollision(world, pos, state, entity);
            }
        }
    }

    /** Whether this place belongs to a ship, but lies outside the box around its blocks. */
    public static boolean isOutsideOwnShip(World world, BlockPos pos) {
        Ship ship = Ships.owning(world, pos);
        AABBic box = ship == null ? null : ship.getShipAABB();
        return box != null && (pos.getX() < box.minX() || pos.getY() < box.minY() || pos.getZ() < box.minZ()
            || pos.getX() >= box.maxX() || pos.getY() >= box.maxY() || pos.getZ() >= box.maxZ());
    }

    /** The chunks of all ships in this world that somebody sees, without the empty ones around them. */
    public static List<ChunkPos> shipChunksWithPlayers(WorldServer world) {
        List<ChunkPos> found = new ArrayList<>();
        ShipServer server = CoreManager.ships();
        if (server == null) return found;
        String dimension = ShipServer.dimensionId(world);
        for (Ship ship : server.getShips().getLoadedShips()) {
            if (!ship.getChunkClaimDimension().equals(dimension)) continue;
            ship.getActiveChunksSet().forEach((x, z) -> {
                PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(x, z);
                if (entry == null || !entry.isSentToPlayers()) return;
                for (ExtendedBlockStorage storage : world.getChunk(x, z).getBlockStorageArray()) {
                    if (storage == Chunk.NULL_BLOCK_STORAGE || storage.isEmpty()) continue;
                    found.add(new ChunkPos(x, z));
                    return;
                }
            });
        }
        return found;
    }

    /** The highest ship block that rain falls on in this column, and how high its top is in the world. */
    public record RainHit(BlockPos block, double height) { }

    /** The lowest place above the world's highest block, and above all ships, where rain still falls. */
    public static BlockPos rainHeight(World world, BlockPos ground) {
        if (ground.getY() >= 256) return ground;
        RainHit hit = rainHit(world, ground);
        return hit == null || hit.height <= ground.getY() ? ground : new BlockPos(ground.getX(), MathHelper.floor(Math.nextDown(hit.height)) + 1, ground.getZ());
    }

    /** Null if there is none above the middle of this block. */
    public static RainHit rainHit(World world, BlockPos ground) {
        if (CoreManager.isShipyard(ground.getX() >> 4, ground.getZ() >> 4)) return null;
        Vec3d from = new Vec3d(ground.getX() + 0.5, 256, ground.getZ() + 0.5);
        Vec3d to = new Vec3d(ground.getX() + 0.5, ground.getY() + 0.5, ground.getZ() + 0.5);
        RainHit highest = null;
        for (Ship ship : Ships.touching(world, new AxisAlignedBB(to.x, to.y, to.z, from.x, from.y, from.z))) {
            RayTraceResult hit = world.rayTraceBlocks(Ships.transform(ship.getWorldToShip(), from), Ships.transform(ship.getWorldToShip(), to), true, true, false);
            if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) continue;
            double height = Ships.transform(ship.getShipToWorld(), hit.hitVec).y;
            if (highest == null || height > highest.height) highest = new RainHit(hit.getBlockPos(), height);
        }
        return highest;
    }
}
