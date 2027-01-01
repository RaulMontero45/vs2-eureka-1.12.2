package io.github.raulmontero45.vs2port.api;

import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;

@FunctionalInterface
public interface ShipLoadListener {
    /** @param blocks how many of each block the ship has, without air */
    void loaded(World world, Ship ship, Map<IBlockState, Integer> blocks);
}
