package io.github.raulmontero45.vs2port.api;

import net.minecraft.util.BlockRenderLayer;
import org.valkyrienskies.core.api.ships.ClientShip;

/** Hears when a ship is drawn. The camera is at the origin, and nothing is turned to the ship yet. */
public interface ShipDrawListener {
    /** Right before the ship's blocks of this layer. */
    default void before(ClientShip ship, BlockRenderLayer layer) { }
    /** And right after. */
    default void after(ClientShip ship, BlockRenderLayer layer) { }
}
