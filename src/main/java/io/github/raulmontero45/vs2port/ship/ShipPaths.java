package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.VS2Config;
import java.util.function.Predicate;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Lets mobs see ships while they look for a way. Mobs think in the world's own block grid, which ships don't fit into, so
 * each block of the grid counts as the ship block that its middle is in.
 */
public final class ShipPaths {

    private ShipPaths() { }

    /** The ship block at this place in the world that isn't air and fits, or null. */
    public static BlockPos shipBlock(World world, BlockPos pos, Predicate<BlockPos> fits) {
        if (!VS2Config.aiOnShips) return null;
        Vec3d middle = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        for (Ship ship : Ships.touching(world, new AxisAlignedBB(middle.x, middle.y, middle.z, middle.x, middle.y, middle.z))) {
            BlockPos there = new BlockPos(Ships.transform(ship.getWorldToShip(), middle));
            if (!world.isAirBlock(there) && fits.test(there)) return there;
        }
        return null;
    }

    /** What a mob should see there: the ship's block, if the world itself has nothing solid. */
    public static IBlockState look(World world, BlockPos pos, IBlockState own) {
        if (own.getMaterial().blocksMovement()) return own;
        BlockPos onShip = shipBlock(world, pos, there -> true);
        return onShip == null ? own : world.getBlockState(onShip);
    }

    /** Whether no ship has something solid there. */
    public static boolean isFree(World world, BlockPos pos) {
        return shipBlock(world, pos, there -> !world.getBlockState(there).getBlock().isPassable(world, there)) == null;
    }
}
