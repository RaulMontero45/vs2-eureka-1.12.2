package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.WalkNodeProcessor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

/** Mobs that walk or fly see the blocks of ships. */
@Mixin(WalkNodeProcessor.class)
public abstract class WalkNodeProcessorMixin {

    @WrapMethod(method = "getPathNodeTypeRaw")
    private PathNodeType vs2port$seeShips(IBlockAccess blocks, int x, int y, int z, Operation<PathNodeType> original) {
        PathNodeType own = original.call(blocks, x, y, z);
        // The hull of a ship is also there where the water is
        if (own != PathNodeType.OPEN && own != PathNodeType.WATER) return own;
        World world = blocks instanceof ChunkCache ? ((ChunkCacheAccessor) blocks).vs2port$getWorld() : blocks instanceof World ? (World) blocks : null;
        BlockPos onShip = world == null ? null : ShipPaths.shipBlock(world, new BlockPos(x, y, z), there -> true);
        return onShip == null ? own : original.call(world, onShip.getX(), onShip.getY(), onShip.getZ());
    }
}
