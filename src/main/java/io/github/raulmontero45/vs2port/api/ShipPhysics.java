package io.github.raulmontero45.vs2port.api;

import io.github.raulmontero45.vs2port.Guard;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.internal.joints.VSJoint;
import org.valkyrienskies.core.internal.world.VsiPhysLevel;

/**
 * Pushes and joins the ships of one dimension from the game thread. Everything happens in the next physics tick. Translated
 * from VS2's GameToPhysicsAdapter, with one method instead of one for each kind of force.
 */
public final class ShipPhysics {

    private static final Map<String, ShipPhysics> ALL = new ConcurrentHashMap<>();

    static { ShipApi.onPhysicsTick(level -> {
        ShipPhysics physics = ALL.get(level.getDimension());
        if (physics != null) physics.physTick((VsiPhysLevel) level);
    }); }

    private record Push(long ship, Consumer<PhysShip> what) { }

    /** In physics ticks, 10 seconds. */
    private static final int MAX_WAIT_FOR_SHIPS = 600;

    private static final class NewJoint {
        VSJoint joint;
        int delay;
        int waited;
        IntConsumer then;
    }

    private final Queue<Push> pushes = new ConcurrentLinkedQueue<>();
    private final Queue<NewJoint> added = new ConcurrentLinkedQueue<>();
    private final Queue<Consumer<VsiPhysLevel>> changes = new ConcurrentLinkedQueue<>();
    private volatile Map<Integer, VSJoint> joints = Map.of();
    private volatile Map<Long, Set<Integer>> byShip = Map.of();

    private ShipPhysics() { }

    /** @param dimension as {@code ship.getChunkClaimDimension()} tells it */
    public static ShipPhysics of(String dimension) { return ALL.computeIfAbsent(dimension, id -> new ShipPhysics()); }

    /** For this mod only. */
    public static void forget() { ALL.clear(); }

    private void physTick(VsiPhysLevel level) {
        for (Push push = pushes.poll(); push != null; push = pushes.poll()) {
            PhysShip ship = level.getShipById(push.ship);
            if (ship == null) continue;
            Push now = push;
            Guard.run(now.what, () -> now.what.accept(ship));
        }
        List<Runnable> then = new ArrayList<>();
        for (int i = added.size(); i > 0; i--) {
            NewJoint one = added.poll();
            if (one == null) break;
            if (one.delay-- > 0) {
                added.add(one);
                continue;
            }
            // On a slow computer, a new ship may take longer than the delay, and the core forgets joints of ships it doesn't have
            if (!(isThere(level, one.joint.getShipId0()) && isThere(level, one.joint.getShipId1())) && one.waited++ < MAX_WAIT_FOR_SHIPS) {
                added.add(one);
                continue;
            }
            int id = level.addJoint(one.joint);
            if (one.then != null) then.add(() -> Guard.run(one.then, () -> one.then.accept(id)));
        }
        for (Consumer<VsiPhysLevel> change = changes.poll(); change != null; change = changes.poll()) {
            Consumer<VsiPhysLevel> now = change;
            Guard.run(now, () -> now.accept(level));
        }
        joints = Map.copyOf(level.getAllJoints());
        byShip = Map.copyOf(level.getJointsByShipIds());
        // Only now, so that they find their joint
        then.forEach(Runnable::run);
    }

    /** No ship means the ground. */
    private static boolean isThere(VsiPhysLevel level, Long ship) { return ship == null || level.getShipById(ship) != null; }

    /** For example {@code push(ship.getId(), s -> s.applyModelForce(force, place))}. */
    public void push(long ship, Consumer<PhysShip> what) { pushes.add(new Push(ship, what)); }

    /**
     * Holds two ships together, or a ship and the ground.
     *
     * @param delay how many physics ticks to wait, for a ship that is only just being made
     * @param then hears its number, on the physics thread; may be null
     */
    public void addJoint(VSJoint joint, int delay, IntConsumer then) {
        NewJoint one = new NewJoint();
        one.joint = joint;
        one.delay = delay;
        one.then = then;
        added.add(one);
    }

    public void updateJoint(int id, VSJoint joint) { changes.add(level -> level.updateJoint(id, joint)); }
    public void removeJoint(int id) { changes.add(level -> level.removeJoint(id)); }
    public void enableCollisionBetween(long a, long b) { changes.add(level -> level.enableCollisionBetween(a, b)); }
    public void disableCollisionBetween(long a, long b) { changes.add(level -> level.disableCollisionBetween(a, b)); }

    /** As of the last physics tick; null if there is none with that number. */
    public VSJoint getJoint(int id) { return joints.get(id); }
    public Map<Integer, VSJoint> getAllJoints() { return joints; }
    public Set<Integer> getJointsOf(long ship) { return byShip.getOrDefault(ship, Set.of()); }

    /** This ship and all that hang on it, directly or not. */
    public Set<Long> getAllConnectedShips(long start) {
        Set<Long> found = new HashSet<>(Set.of(start));
        Deque<Long> next = new ArrayDeque<>(found);
        while (!next.isEmpty()) {
            long ship = next.poll();
            for (int id : getJointsOf(ship)) {
                VSJoint joint = getJoint(id);
                if (joint == null) continue;
                Long other = joint.getShipId0() != null && joint.getShipId0() == ship ? joint.getShipId1() : joint.getShipId0();
                if (other != null && found.add(other)) next.add(other);
            }
        }
        return found;
    }
}
