package io.github.raulmontero45.vs2port.ship;

import org.joml.Vector3d;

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
}
