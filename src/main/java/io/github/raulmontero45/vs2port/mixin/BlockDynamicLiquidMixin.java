package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.block.BlockDynamicLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Liquids don't flow off ships, or they would make them endlessly bigger. From VS2's fluid_escaping_ship_config. */
@Mixin(BlockDynamicLiquid.class)
public abstract class BlockDynamicLiquidMixin {

    @Inject(method = "canFlowInto", at = @At("HEAD"), cancellable = true)
    private void vs2port$stayOnShip(World world, BlockPos pos, IBlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (VS2Config.preventFluidEscapingShip && ShipBlocksNearby.isOutsideOwnShip(world, pos)) cir.setReturnValue(false);
    }
}
