package io.github.raulmontero45.vs2port.api;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Wing;

/** A block that gives a ship lift, once it moves fast enough. From VS2. */
public interface WingBlock {
    /** Null for none. */
    Wing getWing(World world, BlockPos pos, IBlockState state);
}
