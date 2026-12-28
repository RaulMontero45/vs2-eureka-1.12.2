package io.github.raulmontero45.vs2port.ship;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import org.joml.Matrix4dc;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.QueryableShipData;
import org.valkyrienskies.core.api.ships.Ship;

/** Carries entities along with the ship they stand on. Runs after the ships moved. */
public final class ShipDragger {

    /** An entity in the air stays with its ship this long, so that jumping on a moving ship works. From VS2. */
    private static final int MAX_TICKS_IN_AIR = 25;

    private ShipDragger() { }

    public static void carryAll(World world) {
        QueryableShipData<? extends Ship> ships = Ships.of(world);
        if (ships == null) return;
        List<Entity> riders = null;
        for (Entity entity : world.loadedEntityList) {
            if (((ShipRider) entity).vs2port$getShip() == null && !(entity instanceof ShipSeat)) continue;
            if (riders == null) riders = new ArrayList<>();
            riders.add(entity);
        }
        if (riders != null) for (Entity entity : riders) {
            if (entity instanceof ShipSeat) ((ShipSeat) entity).follow();
            else carry(entity, (ShipRider) entity, ships);
        }
    }

    private static void carry(Entity entity, ShipRider rider, QueryableShipData<? extends Ship> ships) {
        Ship ship = ships.getById(rider.vs2port$getShip());
        int ticks = rider.vs2port$getTicksSinceTouch() + 1;
        rider.vs2port$setTicksSinceTouch(ticks);
        // The server gets a player's position from the player's own game, which carries them
        boolean itself = !entity.isRiding() && !(entity instanceof EntityPlayerMP);
        Vector3d carried = rider.vs2port$getCarried();
        if (ship == null || ticks > MAX_TICKS_IN_AIR) {
            rider.vs2port$setShip(null);
            if (itself) {
                entity.motionX += carried.x;
                entity.motionY += carried.y;
                entity.motionZ += carried.z;
            }
            carried.zero();
            return;
        }
        if (!itself) return;
        Matrix4dc before = ship.getPrevTickTransform().getWorldToShip();
        Matrix4dc now = ship.getShipToWorld();
        Vector3d from = new Vector3d(entity.prevPosX, entity.prevPosY, entity.prevPosZ);
        Vector3d move = now.transformPosition(before.transformPosition(from, new Vector3d())).sub(from);
        if (!move.isFinite()) return;
        carried.set(move);
        entity.setPosition(entity.posX + move.x, entity.posY + move.y, entity.posZ + move.z);
        turn(entity, ship);
    }

    /** Turns the entity as far as the ship turned in the last tick. */
    public static void turn(Entity entity, Ship ship) {
        double yaw = Math.toRadians(entity.rotationYaw);
        Vector3d look = ship.getShipToWorld().transformDirection(ship.getPrevTickTransform().getWorldToShip()
            .transformDirection(new Vector3d(-Math.sin(yaw), 0, Math.cos(yaw))));
        // On its side, a ship has no useful direction to turn the entity to
        if (!look.isFinite() || look.x * look.x + look.z * look.z < 0.01) return;
        double turn = Math.toDegrees(Math.atan2(-look.x, look.z) - yaw) % 360;
        if (turn > 180) turn -= 360;
        if (turn < -180) turn += 360;
        entity.rotationYaw += (float) turn;
        entity.setRotationYawHead(entity.getRotationYawHead() + (float) turn);
    }
}
