package io.github.raulmontero45.vs2port.ship;

import net.minecraft.entity.Entity;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;

/** What every entity remembers about the ship it stands on. Added to Minecraft's Entity by a Mixin. */
public interface ShipRider {

    /** Null while not on a ship. */
    Long vs2port$getShip();

    void vs2port$setShip(Long ship);

    int vs2port$getTicksSinceTouch();

    void vs2port$setTicksSinceTouch(int ticks);

    /** How far the ship carried the entity in the last tick. */
    Vector3d vs2port$getCarried();

    /** On a player's screen, where others stand on their ship. On the server, what was last told about this entity. */
    ShipSpot vs2port$getSpot();

    void vs2port$setSpot(ShipSpot spot);

    /** Only for players, on the server: where their own game says they stand. */
    ShipSpot vs2port$getReported();

    void vs2port$setReported(ShipSpot spot);

    /** In a closed room of a ship, where water around the ship doesn't get in. */
    boolean vs2port$isSealed();

    void vs2port$setSealed(boolean sealed);

    /** The ship this entity stands on or sits on, or null. */
    static Long shipOf(Entity entity) {
        if (entity.getRidingEntity() instanceof ShipSeat) {
            Ship ship = ((ShipSeat) entity.getRidingEntity()).getShip();
            return ship == null ? null : ship.getId();
        }
        if (entity.getRidingEntity() != null && ShipyardEntities.isThere(entity.getRidingEntity())) {
            Ship ship = Ships.owning(entity.world, entity.getRidingEntity().getPosition());
            return ship == null ? null : ship.getId();
        }
        // A horse on deck takes its rider along
        if (entity.getRidingEntity() != null) return shipOf(entity.getRidingEntity());
        ShipSpot reported = ((ShipRider) entity).vs2port$getReported();
        return reported != null ? (Long) reported.ship : ((ShipRider) entity).vs2port$getShip();
    }
}
