package io.github.raulmontero45.eurekaport;

import net.minecraft.util.EnumFacing;
import org.joml.AxisAngle4d;
import org.joml.Matrix3dc;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.PhysShip;

/**
 * How one ship is steered. A translation of EurekaShipControl and Stabilize from Eureka, by the Valkyrien Skies team
 * (https://github.com/ValkyrienSkies/Eureka, Apache-2.0), with its settings in EurekaConfig. Changed: written in
 * Java, ships turn the short way when they align, and cruising follows counted key presses.
 */
public final class EurekaControl {

    private static final double ALIGN_THRESHOLD = 0.01;
    private static final double DISASSEMBLE_THRESHOLD = 0.02;
    private static final double GRAVITY = -10;

    /** What the player at the helm wants, each from -1 to 1. */
    record Input(EnumFacing ahead, float forward, float left, float up, boolean sprint, boolean cruise, int cruises) {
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
    volatile int anchors;
    /** Those with a redstone signal. One is enough to hold the ship. */
    volatile int anchorsActive;
    /** Turning to the nearest direction that fits the world's blocks. */
    volatile boolean aligning;
    /** The same, to become blocks again. */
    volatile boolean disassembling;
    /** What the engines gave in the last tick. */
    private volatile double extraForceLinear;
    private volatile double extraForceAngular;
    // What they gave so far in this tick
    private double powerLinear;
    private double powerAngular;
    /** From the center of mass to the farthest corner. */
    volatile double largestDistance = EurekaConfig.maxSizeForTurnSpeedPenalty;
    /** Null when nobody is at the helm. */
    volatile Input player;
    /** What the player last read about cruising. */
    boolean toldCruising;

    // Steering by other mods' blocks, collected during each tick
    private Input pendingExternal;
    private double pendingVerticalSum;
    private int pendingVerticalCount;
    private volatile Input external;
    /** Null when no block asks for a height change. */
    private volatile Double verticalVelocity;

    // Changed by the physics thread
    volatile boolean cruising;
    volatile Input control;
    private int cruisesSeen;
    private double oldSpeed;
    private volatile double angleUntilAligned;
    private volatile Vector3dc positionUntilAligned = new Vector3d();
    private volatile int disassemblingTime;
    private boolean holding;

    boolean isEmpty() { return helms <= 0 && balloons <= 0 && floaters <= 0 && anchors <= 0; }
    boolean canDisassemble(Vector3dc position) { return disassembling && disassemblingTime > 0 && (Math.abs(angleUntilAligned) < DISASSEMBLE_THRESHOLD
        && positionUntilAligned.distanceSquared(position) < 4 || disassemblingTime > EurekaConfig.disassemblingTimeUntilForced); }

    public double enginePower() { return extraForceLinear; }

    public void addPower(double linear, double angular) {
        powerLinear += linear;
        powerAngular += angular;
    }

    /** At the end of every tick. */
    void collectPower() {
        extraForceLinear = powerLinear;
        extraForceAngular = powerAngular;
        powerLinear = 0;
        powerAngular = 0;
        Input pending = pendingExternal;
        external = pending == null ? null
            : new Input(pending.ahead, limit(pending.forward), limit(pending.left), limit(pending.up), false, false, 0);
        pendingExternal = null;
        verticalVelocity = pendingVerticalCount > 0 ? pendingVerticalSum / pendingVerticalCount : null;
        pendingVerticalSum = 0;
        pendingVerticalCount = 0;
    }

    private static float limit(float value) { return Math.max(-1, Math.min(1, value)); }

    /** Several in one tick are added up, and only limited at its end, so that their order doesn't matter. */
    void submitExternalControl(EnumFacing facing, float forward, float left, float up) {
        float f = limit(forward);
        float l = limit(left);
        Input before = pendingExternal;
        if (before == null) {
            pendingExternal = new Input(facing, f, l, limit(up), false, false, 0);
            return;
        }
        EnumFacing to = before.ahead;
        if (facing != to && facing.getAxis().isHorizontal() && to.getAxis().isHorizontal()) {
            // Turn it into the first one's direction
            EnumFacing fromLeft = facing.rotateYCCW();
            EnumFacing toLeft = to.rotateYCCW();
            float x = f * facing.getXOffset() + l * fromLeft.getXOffset();
            float z = f * facing.getZOffset() + l * fromLeft.getZOffset();
            f = x * to.getXOffset() + z * to.getZOffset();
            l = x * toLeft.getXOffset() + z * toLeft.getZOffset();
        }
        pendingExternal = new Input(to, before.forward + f, before.left + l, before.up + limit(up), false, false, 0);
    }

    void submitVerticalVelocity(double velocity) {
        if (!Double.isFinite(velocity)) return;
        pendingVerticalSum += velocity;
        pendingVerticalCount++;
    }

    void physTick(PhysShip ship) {
        double mass = ship.getMass();
        Vector3dc velocity = ship.getVelocity();
        ship.setBuoyantFactor(1 + floaters * Math.min(EurekaConfig.floaterBuoyantLift / mass, EurekaConfig.maxFloaterBuoyantFactor));
        // Fluid drag makes ships hard to drive
        ship.setDoFluidDrag(helms < 1 || EurekaConfig.doFluidDrag);
        double balloonForce = balloons * EurekaConfig.massPerBalloon * -GRAVITY;
        // Balloons without enough engines are weaker
        if (EurekaConfig.maxBalloonsPerEngine > 0 && balloons > 0) {
            balloonForce *= Math.min(1, extraForceLinear * EurekaConfig.maxBalloonsPerEngine / (EurekaConfig.enginePowerLinear * balloons));
        }
        if (helms < 1) {
            cruising = false;
            control = null;
            hold(ship, false);
            if (!EurekaConfig.allowFloatersAndBalloonsOnNonEurekaShips) return;
            // The speed reduces bobbing, by looking at the height the ship will have
            double height = ship.getTransform().getPositionInWorld().y() + velocity.y() * 10;
            balloonForce *= 1 - clamp((height - EurekaConfig.passiveBalloonMinHeight) / (EurekaConfig.passiveBalloonMaxHeight - EurekaConfig.passiveBalloonMinHeight), 0, 1);
            force(ship, new Vector3d(0, Math.min(balloonForce, Math.max(idealUpwardForce(EurekaConfig.balloonElevationMaxSpeed, velocity.y(), mass), 0)), 0));
            return;
        }

        align(ship);
        Input wanted = player;
        // The count starts again with everyone who sits down
        if (wanted == null) cruisesSeen = 0;
        if (anchorsActive > 0) {
            cruising = false;
            if (wanted != null) cruisesSeen = wanted.cruises;
            hold(ship, true);
            return;
        }
        hold(ship, false);
        stabilize(ship, wanted == null && !aligning, wanted == null);
        if (wanted != null) {
            updateCruise(wanted);
            if (!cruising) control = wanted;
        } else if (external != null) {
            control = external;
            cruising = false;
        } else if (!cruising) {
            control = null;
            oldSpeed = 0;
        }

        double upward = 0;
        Input current = control;
        if (current != null) {
            turn(ship, current);
            // How much of the ship's weight the balloons carry
            force(ship, forwardForce(ship, current, Math.min(1, balloonForce / (mass * -GRAVITY))));
            upward = upwardSpeed(current, mass);
        }
        // Only when nobody asks to go up or down
        Double height = verticalVelocity;
        if (height != null && upward == 0) {
            upward = clamp(height, -EurekaConfig.baseImpulseDescendRate, EurekaConfig.baseImpulseElevationRate + EurekaConfig.balloonElevationMaxSpeed);
        }
        double lift = Math.min(balloonForce, Math.max(idealUpwardForce(upward, velocity.y(), mass), 0));
        force(ship, new Vector3d(0, lift - velocity.y() * mass, 0));
    }

    /** An anchor nails the ship to its place. Only lets go of what it held itself. */
    private void hold(PhysShip ship, boolean hold) {
        if (hold || holding) ship.setStatic(hold);
        holding = hold;
    }

    private void align(PhysShip ship) {
        Quaterniond inverse = ship.getTransform().getShipToWorldRotation().invert(new Quaterniond());
        // The same rotation, but the short way around. Otherwise a ship just short of straight ahead would turn a full circle
        if (inverse.w < 0) inverse.set(-inverse.x, -inverse.y, -inverse.z, -inverse.w);
        AxisAngle4d turned = new AxisAngle4d(inverse);
        int target = (int) Math.floor(turned.angle / (Math.PI / 2) + 4.5) % 4;
        double angle = target * (Math.PI / 2) - turned.angle;
        angleUntilAligned = angle;
        if (disassembling) {
            Vector3dc position = ship.getTransform().getPositionInWorld();
            positionUntilAligned = position.floor(new Vector3d());
            force(ship, position.sub(positionUntilAligned, new Vector3d()));
            disassemblingTime++;
        } else {
            disassemblingTime = 0;
        }
        if (!aligning || Math.abs(angle) <= ALIGN_THRESHOLD) return;
        if (Math.abs(angle) < 0.3) angle = Math.copySign(0.3, angle);
        torque(ship, ship.getMomentOfInertia().transform(new Vector3d(turned.x, turned.y, turned.z).mul(-angle * EurekaConfig.stabilizationSpeed)));
    }

    private void updateCruise(Input wanted) {
        // Counted, because a tap can be over before this ever saw the key down: 1.12.2 lets no message through during a long task
        boolean pressed = (wanted.cruises - cruisesSeen) % 2 != 0;
        cruisesSeen = wanted.cruises;
        if (pressed) cruising = !cruising;
        else if (!wanted.cruise && cruising && wanted.wantsSomething() && !wanted.sameWish(control)) cruising = false;
    }

    /** Keeps the ship upright, and stops it when nobody is at the helm. */
    private static void stabilize(PhysShip ship, boolean stopTurning, boolean stop) {
        Quaterniondc rotation = ship.getTransform().getShipToWorldRotation();
        Vector3dc omega = ship.getAngularVelocity();
        Vector3d shipUp = rotation.transform(new Vector3d(0, 1, 0));
        Vector3d worldUp = new Vector3d(0, 1, 0);
        double angle = shipUp.angle(worldUp);
        Vector3d ideal = new Vector3d();
        if (angle > 0.01) ideal.add(shipUp.cross(worldUp, new Vector3d()).normalize().mul(angle));
        ideal.sub(omega.x(), stopTurning ? omega.y() : 0, omega.z());
        Vector3d torque = rotation.transform(ship.getMomentOfInertia().transform(rotation.transformInverse(ideal)));
        double speed = ship.getVelocity().length();
        torque.mul(EurekaConfig.stabilizationTorqueConstant / Math.max(1, speed * speed * EurekaConfig.scaledInstability / ship.getMass() + speed * EurekaConfig.unscaledInstability));
        torque(ship, torque);
        if (!stop) return;

        Vector3d against = new Vector3d(ship.getVelocity()).negate();
        against.y = 0;
        double most = EurekaConfig.linearStabilizeMaxAntiVelocity * (1 - 1 / smoothingATanMax(EurekaConfig.linearMaxMass, ship.getMass() * EurekaConfig.linearMassScaling + 1)) / 10;
        if (against.lengthSquared() > most * most) against.normalize(most);
        force(ship, against.mul(ship.getMass() * (10 - EurekaConfig.antiVelocityMassRelevance)));
    }

    private void turn(PhysShip ship, Input control) {
        Matrix3dc inertia = ship.getMomentOfInertia();
        double omega = ship.getAngularVelocity().y();
        double maxOmega = (EurekaConfig.turnSpeed + extraForceAngular) / largestDistance;
        double maxAlpha = EurekaConfig.turnAcceleration / largestDistance;
        double alpha = maxAlpha * (Math.abs(omega) < maxOmega && control.left != 0 ? control.left : clamp(-omega, -1, 1));
        // The ship leans into the turn
        Quaterniondc rotation = ship.getTransform().getShipToWorldRotation();
        Vector3d banking = rotation.transform(ahead(control));
        banking.y = 0;
        banking.mul(-alpha * 1.5);
        rotation.transform(inertia.transform(rotation.transformInverse(banking)));
        torque(ship, inertia.transform(new Vector3d(0, alpha, 0)).add(banking));
    }

    private Vector3d forwardForce(PhysShip ship, Input control, double liftFraction) {
        Quaterniondc rotation = ship.getTransform().getShipToWorldRotation();
        Vector3d forward = rotation.transform(ahead(control)).normalize();
        double s = 1 / smoothingATanMax(EurekaConfig.linearMaxMass, ship.getMass() * EurekaConfig.linearMassScaling + EurekaConfig.linearBaseMass);
        oldSpeed = oldSpeed * (1 - s) + control.forward * s;
        double scaledMass = ship.getMass() * EurekaConfig.speedMassScale;
        double speed = oldSpeed * EurekaConfig.linearBaseSpeed + speedFromEngines(ship, scaledMass, liftFraction);
        Vector3d up = rotation.transform(new Vector3d(0, 1, 0));
        Vector3d sideways = new Vector3d(ship.getVelocity()).sub(up.mul(up.dot(ship.getVelocity())));
        return forward.mul(speed).sub(sideways).mul(scaledMass);
    }

    private double speedFromEngines(PhysShip ship, double scaledMass, double liftFraction) {
        double power = extraForceLinear;
        if (power == 0) return 0;
        double boost = Math.max((power - EurekaConfig.enginePowerLinear * EurekaConfig.engineBoostOffset) * EurekaConfig.engineBoost, 0);
        boost = power + boost + boost * boost * EurekaConfig.engineBoostExponentialPower;
        // Engines only push what floats, in the air or in the water
        double required = EurekaConfig.waterContactRequiredForNonFlyingShipEngine;
        double waterFactor = required <= 0 ? 1 : Math.min(1, ship.getLiquidOverlap() / required);
        boost *= liftFraction + (1 - liftFraction) * waterFactor;
        return smoothingATanMax(oldSpeed < 0 ? EurekaConfig.maxReverseSpeedFromEngines : EurekaConfig.maxSpeedFromEngines, boost / scaledMass * oldSpeed);
    }

    private double upwardSpeed(Input control, double mass) {
        if (control.up < 0) return control.up * EurekaConfig.baseImpulseDescendRate;
        if (control.up == 0) return 0;
        return control.up * (EurekaConfig.baseImpulseElevationRate + smoothing(2, EurekaConfig.balloonElevationMaxSpeed, balloons * EurekaConfig.massPerBalloon * -GRAVITY / mass));
    }

    private static double idealUpwardForce(double wanted, double velocity, double mass) {
        return (wanted - velocity - GRAVITY / EurekaConfig.elevationSnappiness) * mass * EurekaConfig.elevationSnappiness;
    }

    /** An addon's seat can face up or down, and then no direction is ahead. */
    private static Vector3d ahead(Input control) {
        if (control.ahead.getAxis().isVertical()) return new Vector3d(0, 0, 1);
        return new Vector3d(control.ahead.getXOffset(), 0, control.ahead.getZOffset());
    }
    // One number that isn't finite would make the ship disappear for good

    private static void force(PhysShip ship, Vector3d force) { if (force.isFinite()) ship.applyWorldForceToBodyPos(force, new Vector3d()); }
    private static void torque(PhysShip ship, Vector3d torque) { if (torque.isFinite()) ship.applyWorldTorque(torque); }
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }
    private static double smoothing(double smoothing, double max, double x) { return max - smoothing / (x + smoothing / max); }

    /** Limits x to max, softly. */
    private static double smoothingATanMax(double max, double x) {
        double smoothing = 1 / (max * 0.638);
        return Math.atan(x * smoothing) / smoothing;
    }
}
