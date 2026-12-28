package io.github.raulmontero45.vs2port.ship;

import org.joml.Vector3d;

/**
 * Where an entity stands among the blocks of its ship. Everyone's ships are at a slightly different place at the same
 * moment, so a spot on the ship is the only thing that server and players agree on. VS2 sends the same.
 */
public final class ShipSpot {

    public final long ship;
    /** Where it is now. */
    public final Vector3d at;
    /** Where it is going to be, {@link #steps} ticks from now. */
    public final Vector3d next;
    public float yaw;
    public float nextYaw;
    public float headYaw;
    public float nextHeadYaw;
    public int steps;
    /** Ticks since this was last told. */
    public int age;

    public ShipSpot(long ship, Vector3d at, float yaw, float headYaw) {
        this.ship = ship;
        this.at = new Vector3d(at);
        this.next = new Vector3d(at);
        this.yaw = nextYaw = yaw;
        this.headYaw = nextHeadYaw = headYaw;
    }

    public void goTo(ShipSpot other, int ticks) {
        next.set(other.at);
        nextYaw = other.yaw;
        nextHeadYaw = other.headYaw;
        steps = ticks;
        age = 0;
    }

    void step() {
        if (steps <= 0) return;
        double part = 1.0 / steps--;
        at.lerp(next, part);
        yaw = turn(yaw, nextYaw, part);
        headYaw = turn(headYaw, nextHeadYaw, part);
    }

    boolean isClose(ShipSpot other) {
        return ship == other.ship && at.distanceSquared(other.at) < 1e-5 && Math.abs(yaw - other.yaw) < 1 && Math.abs(headYaw - other.headYaw) < 1;
    }

    private static float turn(float from, float to, double part) {
        double way = (to - from) % 360;
        if (way > 180) way -= 360;
        if (way < -180) way += 360;
        return (float) (from + way * part);
    }
}
