package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mobs that stroll around pick places on top of ship blocks, not inside them. */
@Mixin(RandomPositionGenerator.class)
public abstract class RandomPositionGeneratorMixin {

    @WrapOperation(method = "moveAboveSolid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private static IBlockState vs2port$aboveShips(World world, BlockPos pos, Operation<IBlockState> original) {
        return ShipPaths.look(world, pos, original.call(world, pos));
    }
}
