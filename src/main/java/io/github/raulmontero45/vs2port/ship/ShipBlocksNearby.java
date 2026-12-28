package io.github.raulmontero45.vs2port.ship;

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

    private static AxisAlignedBB transform(AxisAlignedBB box, Matrix4dc matrix) {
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

    /** The chunks of all ships in this world that somebody sees. */
    public static List<ChunkPos> shipChunksWithPlayers(WorldServer world) {
        List<ChunkPos> found = new ArrayList<>();
        ShipServer server = CoreManager.ships();
        if (server == null) return found;
        String dimension = ShipServer.dimensionId(world);
        for (Ship ship : server.getShips().getLoadedShips()) {
            if (!ship.getChunkClaimDimension().equals(dimension)) continue;
            ship.getActiveChunksSet().forEach((x, z) -> {
                PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(x, z);
                if (entry != null && entry.isSentToPlayers()) found.add(new ChunkPos(x, z));
            });
        }
        return found;
    }

    /** The lowest place above the world's highest block, and above all ships, where rain still falls. */
    public static BlockPos rainHeight(World world, BlockPos ground) {
        if (ground.getY() >= 256 || CoreManager.isShipyard(ground.getX() >> 4, ground.getZ() >> 4)) return ground;
        Vec3d from = new Vec3d(ground.getX() + 0.5, 256, ground.getZ() + 0.5);
        Vec3d to = new Vec3d(ground.getX() + 0.5, ground.getY() + 0.5, ground.getZ() + 0.5);
        double highest = Double.NEGATIVE_INFINITY;
        for (Ship ship : Ships.touching(world, new AxisAlignedBB(to.x, to.y, to.z, from.x, from.y, from.z))) {
            RayTraceResult hit = world.rayTraceBlocks(Ships.transform(ship.getWorldToShip(), from), Ships.transform(ship.getWorldToShip(), to), true, true, false);
            if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) highest = Math.max(highest, Ships.transform(ship.getShipToWorld(), hit.hitVec).y);
        }
        return highest <= ground.getY() ? ground : new BlockPos(ground.getX(), MathHelper.floor(Math.nextDown(highest)) + 1, ground.getZ());
    }
}
