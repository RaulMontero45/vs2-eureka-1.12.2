package io.github.raulmontero45.vs2port.api;

import io.github.raulmontero45.vs2port.ship.PhysicsTiles;
import net.minecraft.tileentity.TileEntity;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.world.PhysLevel;

/** A block entity that takes part in the physics. VS2 calls this BlockEntityPhysicsListener. */
public abstract class PhysicsTile extends TileEntity {

    /**
     * Called 60 times a second on the physics thread, so only use volatile fields here, and leave the world alone.
     *
     * @param ship the ship this block is on, or null
     */
    public abstract void physTick(PhysShip ship, PhysLevel level);

    @Override
    public void validate() {
        super.validate();
        PhysicsTiles.add(this);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        PhysicsTiles.remove(this);
    }

    @Override
    public void onChunkUnload() { PhysicsTiles.remove(this); }
}
