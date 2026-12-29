package io.github.raulmontero45.vs2port.api;

import org.valkyrienskies.core.api.world.PhysLevel;

/** For an entity that takes part in the physics. VS2 calls this EntityPhysicsListener. */
public interface PhysicsEntity {
    /** Called 60 times a second on the physics thread, so only use volatile fields here, and leave the world alone. */
    void physTick(PhysLevel level);
}
