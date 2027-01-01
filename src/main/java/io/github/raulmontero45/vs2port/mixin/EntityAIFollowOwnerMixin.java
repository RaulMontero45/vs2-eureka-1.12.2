package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.ai.EntityAIFollowOwner;
import net.minecraft.entity.ai.EntityAIFollowOwnerFlying;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Pets come to who stands on a ship. In newer versions this looks at the same kinds of places as paths, so VS2 only needs its WalkNodeEvaluatorMixin. */
@Mixin({EntityAIFollowOwner.class, EntityAIFollowOwnerFlying.class})
public abstract class EntityAIFollowOwnerMixin {

    @WrapOperation(method = "isTeleportFriendlyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$groundOnShip(World world, BlockPos pos, Operation<IBlockState> original) { return ShipPaths.look(world, pos, original.call(world, pos)); }

    @WrapOperation(method = "isTeleportFriendlyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;isAirBlock(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean vs2port$airOnShip(World world, BlockPos pos, Operation<Boolean> original) { return original.call(world, pos) && ShipPaths.shipBlock(world, pos, there -> true) == null; }
}
