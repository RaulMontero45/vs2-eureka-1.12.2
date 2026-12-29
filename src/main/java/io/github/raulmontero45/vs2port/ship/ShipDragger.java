package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.Network;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.joml.Matrix4dc;
import org.joml.Vector3d;
import org.joml.primitives.AABBdc;
import org.valkyrienskies.core.api.ships.QueryableShipData;
import org.valkyrienskies.core.api.ships.Ship;

/** Carries entities along with the ship they stand on. Runs after the ships moved. */
public final class ShipDragger {

    /** An entity in the air stays with its ship this long, so that jumping on a moving ship works. From VS2. */
    private static final int MAX_TICKS_IN_AIR = 25;

    /** An entity further than this from its ship was teleported away. VS2 doesn't check that, and a turning ship swings it around from there. */
    private static final double MAX_DISTANCE = 16;

    private ShipDragger() { }

    public static void carryAll(World world) {
        QueryableShipData<? extends Ship> ships = Ships.of(world);
        if (ships == null) return;
        List<Entity> riders = null;
        for (Entity entity : world.loadedEntityList) {
            if (((ShipRider) entity).vs2port$getShip() == null && ((ShipRider) entity).vs2port$getSpot() == null
                && ((ShipRider) entity).vs2port$getReported() == null && !(entity instanceof ShipSeat)
                && !(entity.isBeingRidden() && ShipyardEntities.isThere(entity))) continue;
            if (riders == null) riders = new ArrayList<>();
            riders.add(entity);
        }
        if (riders != null) for (Entity entity : riders) {
            if (entity instanceof ShipSeat) {
                ((ShipSeat) entity).follow();
                continue;
            }
            if (ShipyardEntities.isThere(entity)) {
                ShipyardEntities.follow(entity);
                continue;
            }
            ShipRider rider = (ShipRider) entity;
            if (world.isRemote && rider.vs2port$getSpot() != null) {
                stayOnSpot(entity, rider, ships);
                continue;
            }
            if (rider.vs2port$getShip() != null) carry(entity, rider, ships);
            if (!world.isRemote) tellSpot(entity, rider, ships);
        }
    }

    /** Tells everyone who sees the entity where on the ship it stands, or that it left. */
    private static void tellSpot(Entity entity, ShipRider rider, QueryableShipData<? extends Ship> ships) {
        ShipSpot told = rider.vs2port$getSpot();
        ShipSpot now = rider.vs2port$getReported();
        if (now != null && ++now.age > 40) rider.vs2port$setReported(now = null);
        Ship ship = now != null ? ships.getById(now.ship) : rider.vs2port$getShip() == null ? null : ships.getById(rider.vs2port$getShip());
        if (ship == null || entity.isRiding()) {
            if (told != null) Network.sendSpot(entity, null);
            rider.vs2port$setSpot(null);
            return;
        }
        if (now == null) now = spot(entity, ship);
        // Now and then in any case, for players who just came near
        if (told != null && told.isClose(now) && ++told.age < 20) return;
        rider.vs2port$setSpot(new ShipSpot(now.ship, now.at, now.yaw, now.headYaw));
        Network.sendSpot(entity, now);
    }

    public static ShipSpot spot(Entity entity, Ship ship) {
        return new ShipSpot(ship.getId(), ship.getWorldToShip().transformPosition(new Vector3d(entity.posX, entity.posY, entity.posZ)),
            ShipEntities.yawToShip(ship, entity.rotationYaw), ShipEntities.yawToShip(ship, entity.getRotationYawHead()));
    }

    /** Someone else on a player's screen, who has to move exactly like the ship there. */
    private static void stayOnSpot(Entity entity, ShipRider rider, QueryableShipData<? extends Ship> ships) {
        ShipSpot spot = rider.vs2port$getSpot();
        Ship ship = ships.getById(spot.ship);
        if (ship == null || entity.isRiding()) {
            rider.vs2port$setSpot(null);
            return;
        }
        Vector3d before = new Vector3d(spot.at);
        float yaw = entity.rotationYaw;
        spot.step();
        Vector3d at = ship.getShipToWorld().transformPosition(spot.at, new Vector3d());
        entity.setPosition(at.x, at.y, at.z);
        entity.rotationYaw = near(ShipEntities.yawToWorld(ship, spot.yaw), entity.prevRotationYaw);
        if (!(entity instanceof EntityLivingBase)) return;
        EntityLivingBase living = (EntityLivingBase) entity;
        living.rotationYawHead = near(ShipEntities.yawToWorld(ship, spot.headYaw), living.prevRotationYawHead);
        living.renderYawOffset += entity.rotationYaw - yaw;
        // The game only moves the legs of who moves in the world. This adds the steps on the ship to its own formula
        double x = spot.at.x - before.x;
        double z = spot.at.z - before.z;
        float step = Math.min((float) Math.sqrt(x * x + z * z) * 4, 1) * 0.4F;
        living.limbSwingAmount += step;
        living.limbSwing += step;
    }

    /** The same direction, without a full turn between it and the other. */
    private static float near(float yaw, float other) { return other + MathHelper.wrapDegrees(yaw - other); }

    private static void carry(Entity entity, ShipRider rider, QueryableShipData<? extends Ship> ships) {
        Ship ship = ships.getById(rider.vs2port$getShip());
        int ticks = rider.vs2port$getTicksSinceTouch() + 1;
        rider.vs2port$setTicksSinceTouch(ticks);
        // The server gets a player's position from the player's own game, which carries them
        boolean itself = !entity.isRiding() && !(entity instanceof EntityPlayerMP);
        Vector3d carried = rider.vs2port$getCarried();
        if (ship != null && isFar(entity, ship)) {
            rider.vs2port$setShip(null);
            carried.zero();
            return;
        }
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

    private static boolean isFar(Entity entity, Ship ship) {
        AABBdc box = ship.getWorldAABB();
        double x = Math.max(box.minX() - entity.posX, entity.posX - box.maxX());
        double y = Math.max(box.minY() - entity.posY, entity.posY - box.maxY());
        double z = Math.max(box.minZ() - entity.posZ, entity.posZ - box.maxZ());
        return Math.max(x, Math.max(y, z)) > MAX_DISTANCE;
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
