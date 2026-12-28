package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import net.minecraft.block.state.IBlockState;
import net.minecraft.pathfinding.SwimNodeProcessor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fish don't try to swim through a ship. */
@Mixin(SwimNodeProcessor.class)
public abstract class SwimNodeProcessorMixin {

    @WrapOperation(method = "isFree", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/IBlockAccess;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$seeShips(IBlockAccess blocks, BlockPos pos, Operation<IBlockState> original) {
        IBlockState own = original.call(blocks, pos);
        return blocks instanceof ChunkCache ? ShipPaths.look(((ChunkCacheAccessor) blocks).vs2port$getWorld(), pos, own) : own;
    }
}
