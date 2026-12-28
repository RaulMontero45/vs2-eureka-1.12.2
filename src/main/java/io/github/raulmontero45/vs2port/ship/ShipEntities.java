package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;

/** Brings what ship blocks make, such as dropped items, from the place where the blocks are kept to where the ship appears. */
public final class ShipEntities {

    private ShipEntities() { }

    /** The same place, unless it is on a ship. */
    public static Vec3d toWorld(World world, double x, double y, double z) {
        Vec3d place = new Vec3d(x, y, z);
        Ship ship = Ships.owning(world, new BlockPos(place));
        return ship == null ? place : Ships.transform(ship.getShipToWorld(), place);
    }

    /**
     * Turns a speed among the ship's blocks, per tick, into one in the world, and adds how fast the ship moves there.
     * That is not the ship's own speed, because an anchored ship keeps the one it had before.
     */
    public static Vector3d speedToWorld(Ship ship, Vec3d place, double x, double y, double z) {
        Vector3d speed = ship.getShipToWorld().transformDirection(new Vector3d(x, y, z));
        Vector3d from = ship.getPrevTickTransform().getShipToWorld().transformPosition(new Vector3d(place.x, place.y, place.z));
        Vector3d moved = ship.getShipToWorld().transformPosition(new Vector3d(place.x, place.y, place.z)).sub(from);
        // More than that is a teleport
        return moved.isFinite() && moved.length() < 5 ? speed.add(moved) : speed;
    }

    /** Called for every entity that is about to appear. Paintings and item frames belong to their block, so they stay. */
    public static void bringToWorld(World world, Entity entity) {
        shootFromShip(world, entity);
        if (entity instanceof EntityPlayer || entity instanceof EntityHanging || !CoreManager.isShipyard((int) Math.floor(entity.posX) >> 4, (int) Math.floor(entity.posZ) >> 4)) return;
        BlockPos from = new BlockPos(entity);
        Ship ship = Ships.owning(world, from);
        if (ship == null) return;
        if (entity instanceof EntityFallingBlock && !world.isRemote) {
            // It normally removes its block after a moment, but it won't find it anymore
            EntityFallingBlock falling = (EntityFallingBlock) entity;
            if (falling.getBlock() != null && world.getBlockState(from).getBlock() == falling.getBlock().getBlock()) world.setBlockToAir(from);
            falling.fallTime = 1;
        }
        Vec3d at = Ships.transform(ship.getShipToWorld(), entity.getPositionVector());
        Vector3d speed = speedToWorld(ship, entity.getPositionVector(), entity.motionX, entity.motionY, entity.motionZ);
        float yaw = yawToWorld(ship, entity.rotationYaw);
        entity.setLocationAndAngles(at.x, at.y, at.z, yaw, entity.rotationPitch);
        entity.motionX = speed.x;
        entity.motionY = speed.y;
        entity.motionZ = speed.z;
    }

    /** What someone shoots or throws on a moving ship also has the ship's speed. From VS2's thrown_velocity. */
    private static void shootFromShip(World world, Entity entity) {
        Entity owner = entity instanceof EntityArrow ? ((EntityArrow) entity).shootingEntity : entity instanceof EntityThrowable ? ((EntityThrowable) entity).getThrower() : null;
        Long id = world.isRemote || owner == null ? null : ShipRider.shipOf(owner);
        Ship ship = id == null || Ships.of(world) == null ? null : Ships.of(world).getById(id);
        if (ship == null) return;
        Vector3d speed = speedToWorld(ship, Ships.transform(ship.getWorldToShip(), entity.getPositionVector()), 0, 0, 0);
        entity.motionX += speed.x;
        entity.motionY += speed.y;
        entity.motionZ += speed.z;
    }

    public static float yawToWorld(Ship ship, float yaw) { return turned(ship.getShipToWorld().transformDirection(look(yaw)), yaw); }
    public static float yawToShip(Ship ship, float yaw) { return turned(ship.getWorldToShip().transformDirection(look(yaw)), yaw); }

    private static Vector3d look(float yaw) { return new Vector3d(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw))); }

    private static float turned(Vector3d look, float before) {
        // On its side, a ship has no useful direction
        return look.x * look.x + look.z * look.z < 0.01 ? before : (float) Math.toDegrees(Math.atan2(-look.x, look.z));
    }
}
