package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.entity.ai.EntityAIFleeSun;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Skeletons look for shade on ships. */
@Mixin(EntityAIFleeSun.class)
public abstract class EntityAIFleeSunMixin {

    @WrapOperation(method = {"shouldExecute", "findPossibleShelter"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;canSeeSky(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean vs2port$shade(World world, BlockPos pos, Operation<Boolean> original) {
        // One higher, because the deck someone stands on can be in the same block
        return original.call(world, pos) && ShipBlocksNearby.rainHeight(world, pos.up()).getY() <= pos.getY() + 1;
    }
}
