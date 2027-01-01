package io.github.raulmontero45.vs2port.ship;

import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.entity.projectile.EntityLlamaSpit;
import io.github.raulmontero45.vs2port.CoreManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4dc;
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

    /** Called for every entity that is about to appear. Those that live on the ship stay. */
    public static void bringToWorld(World world, Entity entity) {
        shootFromShip(world, entity);
        if (entity instanceof EntityPlayer || ShipyardEntities.stays(entity) || !ShipyardEntities.isThere(entity)) return;
        // The server says so, because the arrow sticks in a ship
        if (world.isRemote && entity instanceof EntityArrow) return;
        BlockPos from = new BlockPos(entity);
        Ship ship = Ships.owning(world, from);
        if (ship == null) return;
        if (entity instanceof EntityFallingBlock && !world.isRemote) {
            // It normally removes its block after a moment, but it won't find it anymore
            EntityFallingBlock falling = (EntityFallingBlock) entity;
            if (falling.getBlock() != null && world.getBlockState(from).getBlock() == falling.getBlock().getBlock()) world.setBlockToAir(from);
            falling.fallTime = 1;
        }
        moveToWorld(entity, ship);
    }

    /** From VS2's WorldEntityHandler. */
    public static void moveToWorld(Entity entity, Ship ship) {
        Vector3d speed = speedToWorld(ship, entity.getPositionVector(), entity.motionX, entity.motionY, entity.motionZ);
        place(entity, Ships.transform(ship.getShipToWorld(), entity.getPositionVector()), speed, ship.getShipToWorld());
        if (entity instanceof EntityArrow || entity instanceof EntityThrowable || entity instanceof EntityFireball) return;
        // From now on the ship carries it like everything that stands on deck
        ((ShipRider) entity).vs2port$setShip(ship.getId());
        ((ShipRider) entity).vs2port$setTicksSinceTouch(0);
    }

    /** From VS2's AbstractShipyardEntityHandler. */
    public static void moveToShip(Entity entity, Ship ship) {
        Vec3d at = Ships.transform(ship.getWorldToShip(), entity.getPositionVector());
        Vector3d speed = new Vector3d(entity.motionX, entity.motionY, entity.motionZ).sub(speedToWorld(ship, at, 0, 0, 0));
        place(entity, at, ship.getWorldToShip().transformDirection(speed), ship.getWorldToShip());
        ((ShipRider) entity).vs2port$setShip(null);
    }

    private static void place(Entity entity, Vec3d at, Vector3d speed, Matrix4dc turn) {
        // Arrows look where they fly, all others the other way around. Like in VS2
        Vector3d look = entity instanceof EntityArrow ? new Vector3d(-speed.x, -speed.y, speed.z)
            : turn.transformDirection(look(entity.rotationYaw, entity.rotationPitch));
        double flat = Math.sqrt(look.x * look.x + look.z * look.z);
        float yaw = turned(look, entity.rotationYaw);
        entity.setLocationAndAngles(at.x, at.y, at.z, yaw, (float) Math.toDegrees(Math.atan2(-look.y, flat)));
        if (entity instanceof EntityFireball fireball) {
            Vector3d power = turn.transformDirection(new Vector3d(fireball.accelerationX, fireball.accelerationY, fireball.accelerationZ));
            fireball.accelerationX = power.x;
            fireball.accelerationY = power.y;
            fireball.accelerationZ = power.z;
        }
        entity.motionX = speed.x;
        entity.motionY = speed.y;
        entity.motionZ = speed.z;
        // Tells the players in this tick. For arrows, that could otherwise take a second
        entity.isAirBorne = true;
    }

    /** What someone shoots or throws on a moving ship also has the ship's speed. From VS2's thrown_velocity. */
    private static void shootFromShip(World world, Entity entity) {
        Entity owner = entity instanceof EntityArrow ? ((EntityArrow) entity).shootingEntity : entity instanceof EntityThrowable ? ((EntityThrowable) entity).getThrower()
            : entity instanceof EntityFireball ? ((EntityFireball) entity).shootingEntity : entity instanceof EntityFishHook ? ((EntityFishHook) entity).getAngler()
            : entity instanceof EntityLlamaSpit ? ((EntityLlamaSpit) entity).owner : null;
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

    private static Vector3d look(float yaw, float pitch) {
        double flat = Math.cos(Math.toRadians(pitch));
        return look(yaw).mul(flat).sub(0, Math.sin(Math.toRadians(pitch)), 0);
    }

    private static float turned(Vector3d look, float before) {
        // On its side, a ship has no useful direction
        return look.x * look.x + look.z * look.z < 0.01 ? before : (float) Math.toDegrees(Math.atan2(-look.x, look.z));
    }
}
