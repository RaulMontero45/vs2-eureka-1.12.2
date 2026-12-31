package io.github.raulmontero45.vs2port.ship;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;
import net.minecraft.world.World;
import org.joml.Matrix4dc;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Villages on ships. From VS2's MixinPOIManager, its villager goals and wave_spawning. In 1.12.2 doors make a village instead of beds
 * and work places. A ship's village has its doors and its center where the ship's blocks are kept, and mobs hear where those appear.
 */
public final class ShipVillages {

    private ShipVillages() { }

    /** Where this block appears. */
    public static BlockPos toWorld(World world, BlockPos pos) {
        Ship ship = world == null ? null : Ships.owning(world, pos);
        return ship == null ? pos : move(ship.getShipToWorld(), pos);
    }

    /** The place as the ship sees it that has this block, unless it already is on a ship. */
    public static BlockPos toShipOf(World world, BlockPos block, BlockPos pos) {
        Ship ship = world == null ? null : Ships.owning(world, block);
        return ship == null || Ships.owning(world, pos) != null ? pos : move(ship.getWorldToShip(), pos);
    }

    /** The nearest village that a new door belongs to. Ships fly away, so they don't share one with the ground or other ships. */
    public static Village forDoor(World world, Iterable<Village> villages, BlockPos door, int distance) {
        Ship ship = Ships.owning(world, door);
        BlockPos at = toWorld(world, door);
        Village nearest = null;
        double best = Double.MAX_VALUE;
        for (Village village : villages) {
            if (village.getVillageDoorInfoList().isEmpty()) continue;
            VillageDoorInfo other = village.getVillageDoorInfoList().get(0);
            if (Ships.owning(world, other.getDoorBlockPos()) != ship) continue;
            double away = village.getCenter().distanceSq(at);
            double most = distance + village.getVillageRadius();
            if (away < best && away <= most * most) {
                nearest = village;
                best = away;
            }
        }
        return nearest;
    }

    private static BlockPos move(Matrix4dc matrix, BlockPos pos) {
        return new BlockPos(Ships.transform(matrix, new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)));
    }
}
