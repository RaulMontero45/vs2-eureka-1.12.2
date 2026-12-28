package io.github.raulmontero45.eurekaport;

import net.minecraft.util.EnumFacing;
import org.joml.Matrix3dc;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.PhysShip;

/**
 * How one ship is steered. A translation of EurekaShipControl and Stabilize from Eureka, by the Valkyrien Skies team
 * (https://github.com/ValkyrienSkies/Eureka, Apache-2.0), with the default values of its settings. Changed: written in
 * Java, and without engines, anchors, redstone control, and taking ships apart.
 */
final class EurekaControl {

    // Names and values from EurekaConfig
    private static final double STABILIZATION_TORQUE_CONSTANT = 15;
    private static final double SCALED_INSTABILITY = 70;
    private static final double UNSCALED_INSTABILITY = 0.1;
    private static final double LINEAR_STABILIZE_MAX_ANTI_VELOCITY = 1;
    private static final double LINEAR_MASS_SCALING = 0.0002;
    private static final double LINEAR_BASE_MASS = 50;
    private static final double LINEAR_MAX_MASS = 10000;
    private static final double LINEAR_BASE_SPEED = 3;
    private static final double ANTI_VELOCITY_MASS_RELEVANCE = 0.8;
    private static final double BASE_IMPULSE_ELEVATION_RATE = 2;
    private static final double BASE_IMPULSE_DESCEND_RATE = 4;
    private static final double BALLOON_ELEVATION_MAX_SPEED = 5.5;
    private static final double ELEVATION_SNAPPINESS = 1;
    private static final double PASSIVE_BALLOON_MIN_HEIGHT = 64;
    private static final double PASSIVE_BALLOON_MAX_HEIGHT = 400;
    private static final double FLOATER_BUOYANT_LIFT = 2000;
    private static final double MAX_FLOATER_BUOYANT_FACTOR = 0.1;
    private static final double MASS_PER_BALLOON = 5000;
    private static final double TURN_SPEED = 3;
    private static final double TURN_ACCELERATION = 10;
    static final double MAX_SIZE_FOR_TURN_SPEED_PENALTY = 16;
    private static final double GRAVITY = -10;

    /** What the player at the helm wants, each from -1 to 1. */
    record Input(EnumFacing ahead, int forward, int left, int up, boolean sprint, boolean cruise) {
        /** The cruise key itself doesn't count as a changed wish. */
        boolean sameWish(Input other) {
            return other != null && ahead == other.ahead && forward == other.forward && left == other.left && up == other.up && sprint == other.sprint;
        }

        boolean wantsSomething() { return forward != 0 || left != 0 || up != 0 || sprint; }
    }

    // Counted by the game thread, read by the physics thread
    volatile int helms;
    volatile int balloons;
    /** Each floater counts as 15, less with a redstone signal. */
    volatile int floaters;
    /** From the center of mass to the farthest corner. */
    volatile double largestDistance = MAX_SIZE_FOR_TURN_SPEED_PENALTY;
    /** Null when nobody is at the helm. */
    volatile Input player;
    /** What the player last read about cruising. */
    boolean toldCruising;

    // Changed by the physics thread
    volatile boolean cruising;
    volatile Input control;
    private boolean wasCruisePressed;
    private double oldSpeed;

    boolean isEmpty() { return helms <= 0 && balloons <= 0 && floaters <= 0; }

    void physTick(PhysShip ship) {
        double mass = ship.getMass();
        Vector3dc velocity = ship.getVelocity();
        ship.setBuoyantFactor(1 + floaters * Math.min(FLOATER_BUOYANT_LIFT / mass, MAX_FLOATER_BUOYANT_FACTOR));
        // Fluid drag makes ships hard to drive
        ship.setDoFluidDrag(helms < 1);
        double balloonForce = balloons * MASS_PER_BALLOON * -GRAVITY;
        if (helms < 1) {
            cruising = false;
            control = null;
            // The speed reduces bobbing, by looking at the height the ship will have
            double height = ship.getTransform().getPositionInWorld().y() + velocity.y() * 10;
            balloonForce *= 1 - clamp((height - PASSIVE_BALLOON_MIN_HEIGHT) / (PASSIVE_BALLOON_MAX_HEIGHT - PASSIVE_BALLOON_MIN_HEIGHT), 0, 1);
            force(ship, new Vector3d(0, Math.min(balloonForce, Math.max(idealUpwardForce(BALLOON_ELEVATION_MAX_SPEED, velocity.y(), mass), 0)), 0));
            return;
        }

        Input wanted = player;
        stabilize(ship, wanted == null);
        if (wanted != null) {
            updateCruise(wanted);
            if (!cruising) control = wanted;
            wasCruisePressed = wanted.cruise;
        } else if (!cruising) {
            control = null;
            oldSpeed = 0;
        }

        double upward = 0;
        Input current = control;
        if (current != null) {
            turn(ship, current);
            force(ship, forwardForce(ship, current));
            upward = upwardSpeed(current, mass);
        }
        double lift = Math.min(balloonForce, Math.max(idealUpwardForce(upward, velocity.y(), mass), 0));
        force(ship, new Vector3d(0, lift - velocity.y() * mass, 0));
    }

    private void updateCruise(Input wanted) {
        if (!wasCruisePressed && wanted.cruise) cruising = !cruising;
        else if (!wanted.cruise && cruising && wanted.wantsSomething() && !wanted.sameWish(control)) cruising = false;
    }

    /** Keeps the ship upright, and stops it when nobody is at the helm. */
    private static void stabilize(PhysShip ship, boolean stop) {
        Quaterniondc rotation = ship.getTransform().getShipToWorldRotation();
        Vector3dc omega = ship.getAngularVelocity();
        Vector3d shipUp = rotation.transform(new Vector3d(0, 1, 0));
        Vector3d worldUp = new Vector3d(0, 1, 0);
        double angle = shipUp.angle(worldUp);
        Vector3d ideal = new Vector3d();
        if (angle > 0.01) ideal.add(shipUp.cross(worldUp, new Vector3d()).normalize().mul(angle));
        ideal.sub(omega.x(), stop ? omega.y() : 0, omega.z());
        Vector3d torque = rotation.transform(ship.getMomentOfInertia().transform(rotation.transformInverse(ideal)));
        double speed = ship.getVelocity().length();
        torque.mul(STABILIZATION_TORQUE_CONSTANT / Math.max(1, speed * speed * SCALED_INSTABILITY / ship.getMass() + speed * UNSCALED_INSTABILITY));
        ship.applyWorldTorque(torque);
        if (!stop) return;

        Vector3d against = new Vector3d(ship.getVelocity()).negate();
        against.y = 0;
        double most = LINEAR_STABILIZE_MAX_ANTI_VELOCITY * (1 - 1 / smoothingATanMax(LINEAR_MAX_MASS, ship.getMass() * LINEAR_MASS_SCALING + 1)) / 10;
        if (against.lengthSquared() > most * most) against.normalize(most);
        force(ship, against.mul(ship.getMass() * (10 - ANTI_VELOCITY_MASS_RELEVANCE)));
    }

    private void turn(PhysShip ship, Input control) {
        Matrix3dc inertia = ship.getMomentOfInertia();
        double omega = ship.getAngularVelocity().y();
        double maxOmega = TURN_SPEED / largestDistance;
        double maxAlpha = TURN_ACCELERATION / largestDistance;
        double alpha = maxAlpha * (Math.abs(omega) < maxOmega && control.left != 0 ? control.left : clamp(-omega, -1, 1));
        // The ship leans into the turn
        Quaterniondc rotation = ship.getTransform().getShipToWorldRotation();
        Vector3d banking = rotation.transform(ahead(control));
        banking.y = 0;
        banking.mul(-alpha * 1.5);
        rotation.transform(inertia.transform(rotation.transformInverse(banking)));
        ship.applyWorldTorque(inertia.transform(new Vector3d(0, alpha, 0)).add(banking));
    }

    private Vector3d forwardForce(PhysShip ship, Input control) {
        Quaterniondc rotation = ship.getTransform().getShipToWorldRotation();
        Vector3d forward = rotation.transform(ahead(control)).normalize();
        double s = 1 / smoothingATanMax(LINEAR_MAX_MASS, ship.getMass() * LINEAR_MASS_SCALING + LINEAR_BASE_MASS);
        oldSpeed = oldSpeed * (1 - s) + control.forward * s;
        Vector3d up = rotation.transform(new Vector3d(0, 1, 0));
        Vector3d sideways = new Vector3d(ship.getVelocity()).sub(up.mul(up.dot(ship.getVelocity())));
        return forward.mul(oldSpeed * LINEAR_BASE_SPEED).sub(sideways).mul(ship.getMass());
    }

    private double upwardSpeed(Input control, double mass) {
        if (control.up < 0) return control.up * BASE_IMPULSE_DESCEND_RATE;
        if (control.up == 0) return 0;
        return control.up * (BASE_IMPULSE_ELEVATION_RATE + smoothing(2, BALLOON_ELEVATION_MAX_SPEED, balloons * MASS_PER_BALLOON * -GRAVITY / mass));
    }

    private static double idealUpwardForce(double wanted, double velocity, double mass) {
        return (wanted - velocity - GRAVITY / ELEVATION_SNAPPINESS) * mass * ELEVATION_SNAPPINESS;
    }

    private static Vector3d ahead(Input control) { return new Vector3d(control.ahead.getXOffset(), 0, control.ahead.getZOffset()); }
    private static void force(PhysShip ship, Vector3d force) { ship.applyWorldForceToBodyPos(force, new Vector3d()); }
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }
    private static double smoothing(double smoothing, double max, double x) { return max - smoothing / (x + smoothing / max); }

    /** Limits x to max, softly. */
    private static double smoothingATanMax(double max, double x) {
        double smoothing = 1 / (max * 0.638);
        return Math.atan(x * smoothing) / smoothing;
    }
}
