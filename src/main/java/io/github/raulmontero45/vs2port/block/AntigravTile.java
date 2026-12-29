package io.github.raulmontero45.vs2port.block;

import io.github.raulmontero45.vs2port.api.PhysicsTile;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.world.PhysLevel;

/** From VS2's TestAntigravBlockEntity. */
public final class AntigravTile extends PhysicsTile {

    @Override
    public void physTick(PhysShip ship, PhysLevel level) {
        if (ship == null) return;
        double gravity = level.getAerodynamicUtils().getAtmosphereForDimension(level.getDimension()).getThird();
        ship.applyWorldForceToBodyPos(new Vector3d(0, ship.getMass() * gravity, 0), new Vector3d());
    }
}
