package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PathNavigateGround.class)
public abstract class PathNavigateGroundMixin {

    /** The game looks for the ground under the target, which would be far below a ship. */
    @WrapOperation(method = "getPathToPos", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$targetOnShips(World world, BlockPos pos, Operation<IBlockState> original) {
        return ShipPaths.look(world, pos, original.call(world, pos));
    }

    /** Mobs take a shortcut where nothing is in the way. */
    @WrapOperation(method = "isPositionClear", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/block/Block;isPassable(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean vs2port$noShortcutThroughShips(Block block, IBlockAccess world, BlockPos pos, Operation<Boolean> original) {
        return original.call(block, world, pos) && (!(world instanceof World) || ShipPaths.isFree((World) world, pos));
    }
}
