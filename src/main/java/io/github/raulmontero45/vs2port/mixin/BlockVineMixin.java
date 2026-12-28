package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.VS2Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vines don't grow beyond ships. From VS2's fluid_escaping_ship_config. */
@Mixin(BlockVine.class)
public abstract class BlockVineMixin {

    @WrapOperation(method = "updateTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"))
    private boolean vs2port$stayOnShip(World world, BlockPos pos, IBlockState state, int flags, Operation<Boolean> original) {
        return VS2Config.preventVinesEscapingShip && ShipBlocksNearby.isOutsideOwnShip(world, pos) || original.call(world, pos, state, flags);
    }
}
